package com.brightforth.social.services;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Makes a file smaller, aiming for half its size or less while it still looks and sounds close to the original.
 * The kind of file is decided from its first bytes. Anything that is not a known picture, video, sound or PDF is zipped.
 */
public class Compressor {
    /** The made file and its content type. */
    public record Made(Path file, String type) {}

    private final String ffmpeg;
    private final String ffprobe;

    public Compressor(String ffmpeg, String ffprobe) {
        this.ffmpeg = ffmpeg;
        this.ffprobe = ffprobe;
    }

    /**
     * Compresses the file called "source" in the folder. [target] is the size to stay under in bytes, or 0 for half.
     * [name] is only used for the entry inside a zip.
     */
    public Made compress(Path dir, String name, long target) throws IOException {
        Path source = dir.resolve("source");
        long size = Files.size(source);
        long aim = target > 0 ? Math.min(target, size / 2) : size / 2;
        byte[] head;
        try (InputStream in = Files.newInputStream(source)) {
            head = in.readNBytes(32);
        }
        String kind = kind(head);
        return switch (kind) {
            case "video" -> video(dir, aim);
            case "audio" -> audio(dir, aim);
            case "gif" -> gif(dir);
            case "jpeg", "png", "webp" -> picture(dir, kind, aim);
            case "pdf" -> pdf(dir, name);
            default -> zip(dir, name);
        };
    }

    static String kind(byte[] b) {
        if (b.length < 12) return "other";
        String s = new String(b, StandardCharsets.ISO_8859_1);
        if (s.startsWith("\u00ff\u00d8\u00ff")) return "jpeg";
        if (s.startsWith("\u0089PNG")) return "png";
        if (s.startsWith("GIF8")) return "gif";
        if (s.startsWith("RIFF") && s.startsWith("WEBP", 8)) return "webp";
        if (s.startsWith("%PDF")) return "pdf";
        if (s.startsWith("ftyp", 4)) return s.startsWith("M4A", 8) ? "audio" : "video";
        if (s.startsWith("\u001aE\u00df\u00a3")) return "video";
        if (s.startsWith("ID3") || s.startsWith("OggS") || s.startsWith("fLaC")
                || s.startsWith("RIFF") && s.startsWith("WAVE", 8)
                || (b[0] & 0xFF) == 0xFF && (b[1] & 0xE0) == 0xE0) {
            return "audio";
        }
        return "other";
    }

    private double seconds(Path dir) throws IOException {
        try {
            return Double.parseDouble(run(dir, 60, List.of(ffprobe, "-v", "error", "-protocol_whitelist", "file",
                    "-show_entries", "format=duration", "-of", "csv=p=0", "source")).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private Made video(Path dir, long aim) throws IOException {
        double seconds = seconds(dir);
        // Kilobits each second that land on the size wanted, keeping some back for sound.
        long total = seconds > 0 ? (long) (aim * 8 / seconds / 1000 * 0.94) : 1500;
        long sound = total > 600 ? 128 : total > 250 ? 96 : 48;
        long picture = Math.max(120, total - sound);
        // Few bits spread over a big frame look worse than a smaller, clean frame.
        int longest = picture >= 2500 ? 1920 : picture >= 900 ? 1280 : picture >= 400 ? 854 : 640;
        List<String> c = new ArrayList<>(List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", "source",
                "-map", "0:v:0", "-map", "0:a:0?",
                "-vf", "scale=w='min(" + longest + ",iw)':h='min(" + longest + ",ih)':force_original_aspect_ratio=decrease,"
                        + "scale=trunc(iw/2)*2:trunc(ih/2)*2,format=yuv420p",
                "-c:v", "libx264", "-preset", "medium", "-b:v", picture + "k", "-maxrate", (picture * 3 / 2) + "k",
                "-bufsize", (picture * 3) + "k", "-c:a", "aac", "-b:a", sound + "k", "-movflags", "+faststart", "-y", "out.mp4"));
        run(dir, 1800, c);
        return new Made(dir.resolve("out.mp4"), "video/mp4");
    }

    private Made audio(Path dir, long aim) throws IOException {
        double seconds = seconds(dir);
        long rate = seconds > 0 ? (long) (aim * 8 / seconds / 1000) : 96;
        rate = Math.max(48, Math.min(128, rate));
        run(dir, 600, List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", "source", "-vn", "-map", "0:a:0",
                "-c:a", "aac", "-b:a", rate + "k", "-movflags", "+faststart", "-y", "out.m4a"));
        return new Made(dir.resolve("out.m4a"), "audio/mp4");
    }

    private Made picture(Path dir, String kind, long aim) throws IOException {
        // A photo stays a JPEG. Others become WebP, which keeps see-through parts.
        boolean jpeg = kind.equals("jpeg");
        String out = jpeg ? "out.jpg" : "out.webp";
        int[][] steps = {{2560, 4, 85}, {2560, 6, 78}, {2048, 7, 72}, {1600, 8, 68}};
        for (int[] step : steps) {
            List<String> c = new ArrayList<>(List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", "source",
                    "-frames:v", "1", "-vf",
                    "scale=w='min(" + step[0] + ",iw)':h='min(" + step[0] + ",ih)':force_original_aspect_ratio=decrease"));
            if (jpeg) {
                c.addAll(List.of("-q:v", String.valueOf(step[1])));
            } else {
                c.addAll(List.of("-c:v", "libwebp", "-quality", String.valueOf(step[2]), "-compression_level", "6"));
            }
            c.addAll(List.of("-y", out));
            run(dir, 120, c);
            if (Files.size(dir.resolve(out)) <= aim) break;
        }
        return new Made(dir.resolve(out), jpeg ? "image/jpeg" : "image/webp");
    }

    private Made gif(Path dir) throws IOException {
        run(dir, 600, List.of(ffmpeg, "-v", "error", "-protocol_whitelist", "file", "-i", "source", "-vf",
                "fps=12,scale=trunc(iw*0.7):-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=160[p];[b][p]paletteuse",
                "-y", "out.gif"));
        return new Made(dir.resolve("out.gif"), "image/gif");
    }

    private Made pdf(Path dir, String name) throws IOException {
        try {
            run(dir, 600, List.of("gs", "-dSAFER", "-dBATCH", "-dNOPAUSE", "-dQUIET", "-sDEVICE=pdfwrite",
                    "-dPDFSETTINGS=/ebook", "-sOutputFile=out.pdf", "source"));
            return new Made(dir.resolve("out.pdf"), "application/pdf");
        } catch (IOException e) {
            // Without Ghostscript the PDF is zipped like any other file.
            return zip(dir, name);
        }
    }

    private Made zip(Path dir, String name) throws IOException {
        String entry = name == null ? "file" : name.replaceAll("[\\\\/\\p{Cntrl}]", "_");
        if (entry.isBlank() || entry.startsWith("..")) entry = "file";
        Path out = dir.resolve("out.zip");
        try (OutputStream to = Files.newOutputStream(out); ZipOutputStream zip = new ZipOutputStream(to)) {
            zip.setLevel(Deflater.BEST_COMPRESSION);
            zip.putNextEntry(new ZipEntry(entry.toLowerCase(Locale.ROOT).equals("out.zip") ? "file" : entry));
            Files.copy(dir.resolve("source"), zip);
            zip.closeEntry();
        }
        return new Made(out, "application/zip");
    }

    private static String run(Path dir, int seconds, List<String> command) throws IOException {
        Path log = Files.createTempFile("compress", ".log");
        try {
            Process p = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true)
                    .redirectOutput(log.toFile()).start();
            if (!p.waitFor(seconds, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("The file took too long to compress");
            }
            String said = new String(Files.readAllBytes(log), StandardCharsets.UTF_8);
            if (p.exitValue() != 0) {
                throw new IOException(command.get(0) + " failed: " + said.substring(Math.max(0, said.length() - 600)));
            }
            return said;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Stopped while compressing");
        } finally {
            Files.deleteIfExists(log);
        }
    }
}
