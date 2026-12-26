package com.brightforth.social.controllers;

import com.brightforth.social.services.UploadLimit;
import com.brightforth.social.services.VideoStudio;
import com.brightforth.social.services.Videos;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.Principal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * The video editor's server side. A video is first read ("open"), which returns still frames for the app to edit on,
 * and is then rendered with the chosen changes. The result is returned to the app, which uploads it wherever it is
 * going: a post, a story or a chat. Working files are temporary and are cleared after two hours.
 */
@RestController
@RequestMapping("/api/v1/media/video")
public class VideoEditController {
    private static final Logger log = LoggerFactory.getLogger(VideoEditController.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    /** A source may be far bigger than the upload limit, because rendering brings it down. */
    private static final long MOST_SOURCE = 500L * 1024 * 1024;
    private static final long MOST_OUTPUT = 200L * 1024 * 1024;
    private static final long MOST_MUSIC = 20L * 1024 * 1024;
    private static final long MOST_OVERLAY = 12L * 1024 * 1024;

    private final VideoStudio studio;
    private final Path work;
    private final UploadLimit limit;
    private final Semaphore busy = new Semaphore(2);

    public VideoEditController(@Value("${video.ffmpeg:ffmpeg}") String ffmpeg,
                               @Value("${video.ffprobe:ffprobe}") String ffprobe,
                               @Value("${video.work-dir:${java.io.tmpdir}/brightforth-video}") String work,
                               UploadLimit limit) {
        this.limit = limit;
        this.studio = new VideoStudio(ffmpeg, ffprobe);
        this.work = Path.of(work);
    }

    @PostMapping("/open")
    public Map<String, Object> open(Principal me, @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > MOST_SOURCE) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Choose a video of up to 500 MB");
        }
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(32);
        }
        String type = Videos.type(head);
        if (type == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The editor takes MP4, MOV and WebM videos");
        }
        if (!studio.available()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Video editing needs ffmpeg on the server");
        }
        clearOld();
        byte[] raw = new byte[16];
        RANDOM.nextBytes(raw);
        String job = HexFormat.of().formatHex(raw);
        Path dir = Files.createDirectories(work.resolve(job));
        save(file, dir.resolve("source"));
        Files.writeString(dir.resolve("owner"), me.getName());
        turn();
        try {
            VideoStudio.Facts f = studio.facts(dir, "source");
            if (f.seconds() > VideoStudio.MOST_SECONDS) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The editor takes videos of up to 10 minutes");
            }
            Files.writeString(dir.resolve("facts"), f.width() + " " + f.height() + " " + f.seconds() + " " + f.sound());
            List<String> frames = f.frames().stream().map(b -> Base64.getEncoder().encodeToString(b)).toList();
            return Map.of("job", job, "width", f.width(), "height", f.height(), "seconds", f.seconds(),
                    "sound", f.sound(), "frames", frames);
        } catch (IOException e) {
            log.warn("Could not read a video: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "That video could not be read");
        } finally {
            busy.release();
        }
    }

    @PostMapping("/render")
    public ResponseEntity<Resource> render(Principal me, @RequestParam String job,
                                           @RequestParam(defaultValue = "0") double start,
                                           @RequestParam(defaultValue = "0") double end,
                                           @RequestParam(defaultValue = "1") double speed,
                                           @RequestParam(defaultValue = "false") boolean mute,
                                           @RequestParam(defaultValue = "1") double volume,
                                           @RequestParam(defaultValue = "1") double musicVolume,
                                           @RequestParam(defaultValue = "false") boolean reverse,
                                           @RequestParam(defaultValue = "false") boolean fade,
                                           @RequestParam(defaultValue = "0") int quarters,
                                           @RequestParam(defaultValue = "false") boolean mirrored,
                                           @RequestParam(defaultValue = "0") double straighten,
                                           @RequestParam(defaultValue = "0") double left,
                                           @RequestParam(defaultValue = "0") double top,
                                           @RequestParam(defaultValue = "1") double wide,
                                           @RequestParam(defaultValue = "1") double high,
                                           @RequestParam(required = false) String matrix,
                                           @RequestParam(defaultValue = "0") double blur,
                                           @RequestParam(required = false) MultipartFile overlay,
                                           @RequestParam(required = false) MultipartFile music) throws IOException {
        Path dir = job.matches("[0-9a-f]{32}") ? work.resolve(job) : null;
        if (dir == null || !Files.exists(dir.resolve("facts"))
                || !Files.readString(dir.resolve("owner")).equals(me.getName())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Open the video again");
        }
        String[] facts = Files.readString(dir.resolve("facts")).split(" ");
        double seconds = Double.parseDouble(facts[2]);
        VideoStudio.Plan plan = new VideoStudio.Plan(start, end, speed, mute, volume, musicVolume, reverse, fade,
                quarters, mirrored, straighten, left, top, wide, high, numbers(matrix), blur).within(seconds);
        if (plan.outSeconds() > VideoStudio.MOST_SECONDS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The finished video would be longer than 10 minutes");
        }
        String top1 = null;
        if (overlay != null && !overlay.isEmpty()) {
            if (overlay.getSize() > MOST_OVERLAY) {
                throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "The drawing layer is too large");
            }
            save(overlay, dir.resolve("overlay.png"));
            top1 = "overlay.png";
        }
        String song = null;
        if (music != null && !music.isEmpty()) {
            if (music.getSize() > MOST_MUSIC || !isAudio(music)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an MP3, M4A, WAV or OGG file of up to 20 MB");
            }
            save(music, dir.resolve("music"));
            song = "music";
        }
        turn();
        try {
            Path out = studio.render(dir, "source", Integer.parseInt(facts[0]), Integer.parseInt(facts[1]),
                    Boolean.parseBoolean(facts[3]), plan, top1, song, limit.bytes(MOST_OUTPUT));
            Files.setLastModifiedTime(dir, FileTime.from(Instant.now()));
            return ResponseEntity.ok().contentType(MediaType.parseMediaType("video/mp4"))
                    .body(new FileSystemResource(out));
        } catch (IOException e) {
            log.warn("Could not render a video: {}", e.getMessage());
            String why = e.getMessage() != null && !e.getMessage().startsWith("ffmpeg") ? e.getMessage()
                    : "The video could not be processed";
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, why);
        } finally {
            busy.release();
        }
    }

    private void turn() {
        try {
            if (busy.tryAcquire(60, TimeUnit.SECONDS)) return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Other videos are being processed. Try again shortly");
    }

    private static void save(MultipartFile file, Path to) throws IOException {
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Looks at the first bytes, so that only real audio is handed to ffmpeg. */
    static boolean isAudio(MultipartFile f) throws IOException {
        byte[] b;
        try (InputStream in = f.getInputStream()) {
            b = in.readNBytes(12);
        }
        if (b.length < 12) return false;
        String s = new String(b, java.nio.charset.StandardCharsets.ISO_8859_1);
        boolean mp3 = s.startsWith("ID3") || (b[0] & 0xFF) == 0xFF && (b[1] & 0xE0) == 0xE0;
        return mp3 || s.startsWith("OggS") || s.startsWith("fLaC") || s.startsWith("RIFF") && s.endsWith("WAVE")
                || s.substring(4, 8).equals("ftyp");
    }

    private static double[] numbers(String list) {
        if (list == null || list.isBlank()) return null;
        String[] parts = list.split(",");
        if (parts.length != 20) return null;
        double[] out = new double[20];
        try {
            for (int i = 0; i < 20; i++) {
                out[i] = Double.parseDouble(parts[i]);
                if (!Double.isFinite(out[i])) return null;
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
    }

    /** Removes working folders that have not been used for two hours. */
    private void clearOld() throws IOException {
        if (!Files.isDirectory(work)) return;
        Instant cutoff = Instant.now().minus(Duration.ofHours(2));
        List<Path> old;
        try (Stream<Path> jobs = Files.list(work)) {
            old = jobs.filter(p -> p.getFileName().toString().matches("[0-9a-f]{32}")).filter(p -> {
                try {
                    return Files.getLastModifiedTime(p).toInstant().isBefore(cutoff);
                } catch (IOException e) {
                    return false;
                }
            }).toList();
        }
        for (Path job : old) {
            try (Stream<Path> files = Files.walk(job)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }
}
