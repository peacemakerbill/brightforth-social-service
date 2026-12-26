package com.brightforth.social.services;

/** Decides whether uploaded bytes are a video we are willing to serve, by looking at the bytes and not the file name. */
public final class Videos {
    /** The most a stored video can ever be. The administrator's limit is usually lower. */
    public static final int MAX_BYTES = 200 * 1024 * 1024;

    private Videos() {}

    /** The content type for an MP4, QuickTime or WebM video, or null for anything else. Pass at least the first 12 bytes. */
    public static String type(byte[] b) {
        if (b == null || b.length < 12) return null;
        if (b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') {
            boolean quicktime = b[8] == 'q' && b[9] == 't';
            return quicktime ? "video/quicktime" : "video/mp4";
        }
        if ((b[0] & 0xFF) == 0x1A && (b[1] & 0xFF) == 0x45 && (b[2] & 0xFF) == 0xDF && (b[3] & 0xFF) == 0xA3) return "video/webm";
        return null;
    }

    /** The file extension that goes with a content type from this class. */
    public static String extension(String type) {
        return switch (type) {
            case "video/quicktime" -> "mov";
            case "video/webm" -> "webm";
            default -> "mp4";
        };
    }
}
