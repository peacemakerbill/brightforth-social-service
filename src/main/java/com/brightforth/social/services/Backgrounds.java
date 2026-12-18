package com.brightforth.social.services;

import java.util.List;

/** The patterned backgrounds a text-only post can have. The app draws them, and this list says which ones exist. */
public final class Backgrounds {
    public static final List<String> IDS = List.of(
            "midnight-grid", "dusk-dots", "ocean-waves", "forest-hex", "ember-stripes", "rose-rings", "gold-chevrons",
            "slate-blueprint", "sunrise-rays", "mint-scales", "plum-triangles", "sand-contours", "paper-lines", "cream-dots");

    /** The most characters a post with a background can have, so the words stay large enough to read. */
    public static final int MOST_CHARACTERS = 300;

    private Backgrounds() {}

    public static boolean valid(String id) {
        return id != null && IDS.contains(id);
    }
}
