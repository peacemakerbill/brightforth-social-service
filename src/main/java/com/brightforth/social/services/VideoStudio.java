package com.brightforth.social.services;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

/**
 * Edits videos with ffmpeg: it reads a few still frames for the app to edit on, then renders the finished video.
 * Commands are run as argument lists, never through a shell, and only local files are opened.
 */
public class VideoStudio {
    public static final int MOST_SECONDS = 600;
    private static final int LONGEST_SIDE = 1280;

    private final String ffmpeg;
    private final String ffprobe;

    public VideoStudio(String ffmpeg, String ffprobe) {
        this.ffmpeg = ffmpeg;
        this.ffprobe = ffprobe;
    }

    /** What the app needs to know about an uploaded video. */
    public record Facts(int width, int height, double seconds, boolean sound, List<byte[]> frames) {}

    /** What to do to the video. Crop values are fractions of the turned picture. */
    public record Plan(double start, double end, double speed, boolean mute, double volume, double musicVolume,
                       boolean reverse, boolean fade, int quarters, boolean mirrored, double straighten,
                       double left, double top, double wide, double high, double[] matrix, double blur) {

        /** The same plan with every value inside the range that can be rendered, for a video of this length. */
        public Plan within(double seconds) {
            double s = clamp(start, 0, Math.max(0, seconds - 0.2));
            double e = end <= 0 ? seconds : clamp(end, s + 0.2, seconds);
            double l = clamp(left, 0, 0.95);
            double t = clamp(top, 0, 0.95);
            return new Plan(s, e, clamp(speed, 0.25, 3), mute, clamp(volume, 0, 2), clamp(musicVolume, 0, 2), reverse, fade,
                    Math.floorMod(quarters, 4), mirrored, clamp(straighten, -20, 20), l, t,
                    clamp(wide, 0.05, 1 - l), clamp(high, 0.05, 1 - t),
                    matrix != null && matrix.length == 20 ? matrix : null, clamp(blur, 0, 1));
        }

        public double outSeconds() {
            return (end - start) / speed;
        }
    }

    static double clamp(double v, double least, double most) {
        if (Double.isNaN(v)) return least;
        return Math.max(least, Math.min(most, v));
    }

    public boolean available() {
        try {
            run(Path.of("."), 20, List.of(ffmpeg, "-version"));
            run(Path.of("."), 20, List.of(ffprobe, "-version"));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public Facts facts(Path dir, String video) throws IOException {
        double seconds = seconds(dir, video);
        if (seconds <= 0) throw new IOException("The video has no length");
        boolean sound = !run(dir, 60, List.of(ffprobe, "-v", "error", "-protocol_whitelist", "file", "-select_streams", "a",
                "-show_entries", "stream=index", "-of", "csv=p=0", video)).isBlank();
        run(dir, 120, List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", video, "-frames:v", "1", "-y", "first.png"));
        var first = ImageIO.read(dir.resolve("first.png").toFile());
        if (first == null) throw new IOException("No picture could be read from the video");

        int count = (int) clamp(Math.ceil(Math.min(seconds, MOST_SECONDS) * 10), 12, 240);
        run(dir, 300, List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", video, "-an",
                "-vf", "fps=" + number(count / Math.min(seconds, MOST_SECONDS))
                        + ",scale=420:420:force_original_aspect_ratio=decrease",
                "-frames:v", String.valueOf(count), "-q:v", "6", "-y", "frame%03d.jpg"));
        List<byte[]> frames = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            Path f = dir.resolve(String.format(Locale.ROOT, "frame%03d.jpg", i));
            if (!Files.exists(f)) break;
            frames.add(Files.readAllBytes(f));
        }
        if (frames.isEmpty()) throw new IOException("No picture could be read from the video");
        if (sound) {
            // The sound on its own, so that the preview can be heard.
            run(dir, 300, List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", video, "-vn", "-map", "0:a:0",
                    "-c:a", "aac", "-b:a", "96k", "-ac", "2", "-movflags", "+faststart", "-y", "sound.m4a"));
        }
        return new Facts(first.getWidth(), first.getHeight(), seconds, sound, frames);
    }

    /** The same sound played backwards, made the first time it is asked for. */
    public synchronized Path backwards(Path dir) throws IOException {
        Path out = dir.resolve("back.m4a");
        if (!Files.exists(out)) {
            run(dir, 300, List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", "sound.m4a", "-af", "areverse",
                    "-c:a", "aac", "-b:a", "96k", "-y", "back.m4a"));
        }
        return out;
    }

    /** One piece of one video, for joining. */
    public record Part(Path video, double start, double end, boolean sound) {}

    /**
     * Joins pieces into out.mp4 in the folder. The first piece sets the shape of the picture; others are fitted
     * inside it, and pieces without sound are silent.
     */
    public Path join(Path dir, List<Part> parts) throws IOException {
        run(dir, 120, List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", parts.get(0).video().toString(),
                "-frames:v", "1", "-y", "shape.png"));
        var first = ImageIO.read(dir.resolve("shape.png").toFile());
        if (first == null) throw new IOException("No picture could be read from the video");
        double shrink = Math.min(1, (double) LONGEST_SIDE / Math.max(first.getWidth(), first.getHeight()));
        run(dir, 900, joinCommand(parts, even(first.getWidth() * shrink), even(first.getHeight() * shrink)));
        return dir.resolve("out.mp4");
    }

    List<String> joinCommand(List<Part> parts, int w, int h) {
        List<String> c = new ArrayList<>(List.of(ffmpeg, "-v", "error"));
        StringBuilder graph = new StringBuilder();
        StringBuilder both = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            c.addAll(List.of("-protocol_whitelist", "file", "-ss", number(p.start()), "-t", number(p.end() - p.start()),
                    "-i", p.video().toString()));
            graph.append('[').append(i).append(":v]setpts=PTS-STARTPTS,scale=").append(w).append(':').append(h)
                    .append(":force_original_aspect_ratio=decrease,pad=").append(w).append(':').append(h)
                    .append(":(ow-iw)/2:(oh-ih)/2,setsar=1,fps=30,format=yuv420p[v").append(i).append("];");
            if (p.sound()) {
                graph.append('[').append(i).append(":a]asetpts=PTS-STARTPTS,aformat=sample_rates=44100:channel_layouts=stereo,")
                        .append("apad,atrim=0:").append(number(p.end() - p.start())).append("[a").append(i).append("];");
            } else {
                graph.append("anullsrc=r=44100:cl=stereo,atrim=0:").append(number(p.end() - p.start()))
                        .append("[a").append(i).append("];");
            }
            both.append("[v").append(i).append("][a").append(i).append(']');
        }
        graph.append(both).append("concat=n=").append(parts.size()).append(":v=1:a=1[v][a]");
        c.addAll(List.of("-filter_complex", graph.toString(), "-map", "[v]", "-map", "[a]", "-c:v", "libx264", "-preset",
                "veryfast", "-crf", "21", "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart", "-y", "out.mp4"));
        return c;
    }

    /** A picture drawn on top for part of the time. Times are seconds into the finished video. */
    public record Layer(String file, double from, double to) {}

    private double seconds(Path dir, String video) throws IOException {
        String said = run(dir, 60, List.of(ffprobe, "-v", "error", "-protocol_whitelist", "file",
                "-show_entries", "format=duration", "-of", "csv=p=0", video)).trim();
        try {
            return Double.parseDouble(said);
        } catch (NumberFormatException e) {
            // Some recordings do not say how long they are, so they are read to the end.
            String log = run(dir, 300, List.of(ffmpeg, "-protocol_whitelist", "file,pipe", "-i", video, "-f", "null", "-"));
            int at = log.lastIndexOf("time=");
            if (at < 0 || log.length() < at + 16) return 0;
            String[] p = log.substring(at + 5, at + 16).trim().split(":");
            if (p.length != 3) return 0;
            return Integer.parseInt(p[0]) * 3600 + Integer.parseInt(p[1]) * 60 + Double.parseDouble(p[2]);
        }
    }

    /**
     * Renders into out.mp4 in the job folder. The overlay is a picture of everything drawn on top (null for none),
     * and music is an audio file to add (null for none). Both are names inside the folder.
     */
    public Path render(Path dir, String video, int width, int height, boolean sound, Plan plan, String overlay,
                       String music, long mostBytes, List<Layer> layers) throws IOException {
        if (plan.reverse() && plan.outSeconds() > 60) {
            throw new IOException("Only a video of up to 60 seconds can be played backwards");
        }
        if (plan.matrix() != null) Files.writeString(dir.resolve("grade.cube"), cube(plan.matrix()));
        run(dir, 900, command(video, width, height, sound, plan, overlay, music, mostBytes, layers));
        return dir.resolve("out.mp4");
    }

    List<String> command(String video, int width, int height, boolean sound, Plan plan, String overlay, String music,
                         long mostBytes, List<Layer> layers) {
        boolean sideways = plan.quarters() % 2 == 1;
        double turnedW = sideways ? height : width;
        double turnedH = sideways ? width : height;
        double cropW = turnedW * plan.wide();
        double cropH = turnedH * plan.high();
        double length = plan.outSeconds();
        // The bit rate that keeps the finished file under the upload limit. A low rate gets a smaller picture.
        long rate = (long) Math.max(150, Math.min(4000, mostBytes * 8 * 0.9 / Math.max(1, length) / 1000 - 160));
        int side = rate >= 1000 ? LONGEST_SIDE : rate >= 500 ? 854 : 640;
        double shrink = Math.min(1, side / Math.max(cropW, cropH));
        int w = even(cropW * shrink);
        int h = even(cropH * shrink);

        List<String> video1 = new ArrayList<>();
        video1.add("setpts=(PTS-STARTPTS)/" + number(plan.speed()));
        if (plan.quarters() == 1) video1.add("transpose=1");
        if (plan.quarters() == 2) video1.add("transpose=1,transpose=1");
        if (plan.quarters() == 3) video1.add("transpose=2");
        if (plan.mirrored()) video1.add("hflip");
        video1.add("crop=iw*" + number(plan.wide()) + ":ih*" + number(plan.high()) + ":iw*" + number(plan.left())
                + ":ih*" + number(plan.top()));
        if (Math.abs(plan.straighten()) > 0.05) {
            double a = Math.toRadians(plan.straighten());
            double ratio = Math.max((double) w / h, (double) h / w);
            double cover = Math.abs(Math.cos(a)) + Math.abs(Math.sin(a)) * ratio;
            int bigW = even(w * cover) + 2;
            int bigH = even(h * cover) + 2;
            video1.add("scale=" + bigW + ":" + bigH);
            video1.add("rotate=" + number(a));
            video1.add("crop=" + w + ":" + h);
        } else {
            video1.add("scale=" + w + ":" + h);
        }
        video1.add("setsar=1");
        if (plan.matrix() != null) video1.add("format=rgb24,lut3d=grade.cube");
        if (plan.blur() > 0) video1.add("gblur=sigma=" + number(plan.blur() * w * 0.02));
        if (plan.reverse()) video1.add("reverse,setpts=PTS-STARTPTS");

        List<String> c = new ArrayList<>(List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file",
                "-ss", number(plan.start()), "-t", number(plan.end() - plan.start()), "-i", video));
        int next = 1;
        int overlayAt = -1;
        int musicAt = -1;
        if (overlay != null) {
            c.addAll(List.of("-protocol_whitelist", "file", "-i", overlay));
            overlayAt = next++;
        }
        if (music != null) {
            c.addAll(List.of("-protocol_whitelist", "file", "-stream_loop", "-1", "-i", music));
            musicAt = next++;
        }
        int layerAt = musicAt > 0 ? musicAt + 1 : next;
        for (Layer layer : layers) {
            c.addAll(List.of("-protocol_whitelist", "file", "-i", layer.file()));
        }

        StringBuilder graph = new StringBuilder("[0:v]").append(String.join(",", video1)).append("[base]");
        String last = "base";
        if (overlayAt > 0) {
            graph.append(";[").append(overlayAt).append(":v]scale=").append(w).append(':').append(h).append("[top]")
                    .append(";[base][top]overlay=0:0[drawn]");
            last = "drawn";
        }
        for (int i = 0; i < layers.size(); i++) {
            Layer layer = layers.get(i);
            graph.append(";[").append(layerAt + i).append(":v]scale=").append(w).append(':').append(h).append("[l").append(i)
                    .append("];[").append(last).append("][l").append(i).append("]overlay=0:0:enable='between(t,")
                    .append(number(layer.from())).append(',').append(number(layer.to())).append(")'[timed").append(i).append(']');
            last = "timed" + i;
        }
        List<String> finish = new ArrayList<>();
        if (plan.fade() && length > 1.2) {
            finish.add("fade=t=in:d=0.5");
            finish.add("fade=t=out:st=" + number(length - 0.5) + ":d=0.5");
        }
        finish.add("format=yuv420p");
        graph.append(";[").append(last).append(']').append(String.join(",", finish)).append("[v]");

        List<String> parts = new ArrayList<>();
        boolean own = sound && !plan.mute();
        if (own) {
            List<String> a = new ArrayList<>();
            a.add("asetpts=PTS-STARTPTS");
            a.addAll(tempo(plan.speed()));
            if (plan.reverse()) a.add("areverse");
            a.add("volume=" + number(plan.volume()));
            graph.append(";[0:a]").append(String.join(",", a)).append("[own]");
            parts.add("own");
        }
        if (musicAt > 0) {
            graph.append(";[").append(musicAt).append(":a]atrim=0:").append(number(length))
                    .append(",asetpts=PTS-STARTPTS,volume=").append(number(plan.musicVolume())).append("[music]");
            parts.add("music");
        }
        String audio = null;
        if (parts.size() == 2) {
            graph.append(";[own][music]amix=inputs=2:duration=longest:normalize=0[mix]");
            audio = "mix";
        } else if (parts.size() == 1) {
            audio = parts.get(0);
        }
        if (audio != null && plan.fade() && length > 1.2) {
            graph.append(";[").append(audio).append("]afade=t=in:d=0.5,afade=t=out:st=").append(number(length - 0.5))
                    .append(":d=0.5[faded]");
            audio = "faded";
        }

        c.addAll(List.of("-filter_complex", graph.toString(), "-map", "[v]"));
        if (audio != null) c.addAll(List.of("-map", "[" + audio + "]", "-c:a", "aac", "-b:a", "128k", "-ac", "2"));
        c.addAll(List.of("-c:v", "libx264", "-preset", "veryfast", "-crf", "25", "-maxrate", rate + "k", "-bufsize",
                (rate * 2) + "k", "-t", number(length), "-movflags", "+faststart", "-y", "out.mp4"));
        return c;
    }

    /**
     * Turns a rendered MP4 back into an animated GIF no bigger than [mostBytes], smaller and with fewer frames
     * until it fits.
     */
    public Path gif(Path dir, long mostBytes) throws IOException {
        Path out = dir.resolve("out.gif");
        int[][] steps = {{480, 15}, {360, 12}, {270, 10}, {200, 8}};
        for (int[] step : steps) {
            run(dir, 600, List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", "out.mp4", "-vf",
                    "fps=" + step[1] + ",scale=w='min(" + step[0] + ",iw)':h='min(" + step[0]
                            + ",ih)':force_original_aspect_ratio=decrease:flags=lanczos,split[a][b];[a]palettegen[p];[b][p]paletteuse",
                    "-loop", "0", "-y", "out.gif"));
            if (Files.size(out) <= mostBytes) return out;
        }
        throw new IOException("The GIF is still too large. Trim it shorter");
    }

    private static List<String> tempo(double speed) {
        List<String> out = new ArrayList<>();
        double left = speed;
        while (left < 0.5) {
            out.add("atempo=0.5");
            left /= 0.5;
        }
        while (left > 2) {
            out.add("atempo=2");
            left /= 2;
        }
        if (Math.abs(left - 1) > 0.001) out.add("atempo=" + number(left));
        return out;
    }

    /** A colour look-up table that applies the app's colour matrix, so the video matches the preview. */
    static String cube(double[] m) {
        int n = 33;
        StringBuilder out = new StringBuilder("LUT_3D_SIZE ").append(n).append('\n');
        for (int b = 0; b < n; b++) {
            for (int g = 0; g < n; g++) {
                for (int r = 0; r < n; r++) {
                    double[] in = {r / (n - 1.0), g / (n - 1.0), b / (n - 1.0)};
                    for (int row = 0; row < 3; row++) {
                        double v = m[row * 5] * in[0] + m[row * 5 + 1] * in[1] + m[row * 5 + 2] * in[2]
                                + m[row * 5 + 3] + m[row * 5 + 4] / 255.0;
                        out.append(number(clamp(v, 0, 1))).append(row < 2 ? ' ' : '\n');
                    }
                }
            }
        }
        return out.toString();
    }

    private static int even(double v) {
        return Math.max(2, (int) Math.round(v / 2) * 2);
    }

    private static String number(double v) {
        return String.format(Locale.ROOT, "%.5f", v);
    }

    private static String run(Path dir, int seconds, List<String> command) throws IOException {
        Path log = Files.createTempFile("ffmpeg", ".log");
        try {
            Process p = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true)
                    .redirectOutput(log.toFile()).start();
            if (!p.waitFor(seconds, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("The video took too long to process");
            }
            String said = new String(Files.readAllBytes(log), StandardCharsets.UTF_8);
            if (p.exitValue() != 0) {
                throw new IOException("ffmpeg failed: " + said.substring(Math.max(0, said.length() - 600)));
            }
            return said;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Stopped while processing the video");
        } finally {
            Files.deleteIfExists(log);
        }
    }
}
