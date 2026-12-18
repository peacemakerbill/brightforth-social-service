package com.brightforth.social.services;

import java.util.List;

/** What a new post may contain. Returns the sentence to show the person when it does not fit, or null when it is fine. */
public final class PostRules {
    public static final int MOST_PICTURES = 4;

    private PostRules() {}

    /** The kind of an uploaded file, from its content type: image, gif or video. Null for anything else. */
    public static String kindOf(String contentType) {
        if (contentType == null) return null;
        if (contentType.equals("image/gif")) return "gif";
        if (contentType.startsWith("image/")) return "image";
        if (contentType.startsWith("video/")) return "video";
        return null;
    }

    /**
     * @param text       the words, possibly empty
     * @param kinds      the kind of each attached file
     * @param repost     whether the post shares another post
     * @param background the chosen background, or null
     */
    public static String check(String text, List<String> kinds, boolean repost, String background) {
        String words = text == null ? "" : text.strip();
        long videos = kinds.stream().filter("video"::equals).count();
        long pictures = kinds.size() - videos;
        if (words.isEmpty() && kinds.isEmpty() && !repost) return "Write something, or add a picture or a video";
        if (videos > 1 || (videos == 1 && pictures > 0)) return "A post can have one video, or pictures, but not both";
        if (pictures > MOST_PICTURES) return "A post can have up to " + MOST_PICTURES + " pictures";
        if (background != null && !background.isBlank()) {
            if (!Backgrounds.valid(background)) return "That background is not available";
            if (!kinds.isEmpty() || repost) return "A background is only for posts with words and nothing else";
            if (words.isEmpty()) return "Write something to put on the background";
            if (words.codePointCount(0, words.length()) > Backgrounds.MOST_CHARACTERS) {
                return "A post with a background can have up to " + Backgrounds.MOST_CHARACTERS + " characters";
            }
        }
        return null;
    }
}
