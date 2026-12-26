package com.brightforth.social.controllers;

import com.brightforth.social.services.Compressor;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** The compressor behind the app's Compress button. Nothing is kept: the file is deleted once the answer is sent. */
@RestController
public class CompressController {
    private static final Logger log = LoggerFactory.getLogger(CompressController.class);
    private static final long MOST = 500L * 1024 * 1024;

    private final Compressor compressor;
    private final Semaphore busy = new Semaphore(2);

    public CompressController(@Value("${video.ffmpeg:ffmpeg}") String ffmpeg,
                              @Value("${video.ffprobe:ffprobe}") String ffprobe) {
        this.compressor = new Compressor(ffmpeg, ffprobe);
    }

    @PostMapping("/api/v1/media/compress")
    public ResponseEntity<Resource> compress(@RequestParam("file") MultipartFile file,
                                             @RequestParam(defaultValue = "0") long target) throws IOException {
        if (file.isEmpty() || file.getSize() > MOST) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Choose a file of up to 500 MB");
        }
        try {
            if (!busy.tryAcquire(60, TimeUnit.SECONDS)) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Other files are being compressed. Try again shortly");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Try again shortly");
        }
        Path dir = Files.createTempDirectory("brightforth-compress");
        boolean handedOver = false;
        try {
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, dir.resolve("source"), StandardCopyOption.REPLACE_EXISTING);
            }
            Compressor.Made made = compressor.compress(dir, file.getOriginalFilename(), Math.max(0, target));
            // The folder goes once the answer has been read.
            InputStream out = new java.io.FilterInputStream(Files.newInputStream(made.file())) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        clear(dir);
                    }
                }
            };
            handedOver = true;
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(made.type())).body(new InputStreamResource(out));
        } catch (IOException e) {
            log.warn("Could not compress a file: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "That file could not be compressed");
        } finally {
            busy.release();
            if (!handedOver) clear(dir);
        }
    }

    private static void clear(Path dir) {
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            log.warn("Could not clear a temporary folder: {}", e.getMessage());
        }
    }
}
