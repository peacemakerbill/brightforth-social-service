package com.brightforth.social.services;

import java.util.List;

/** The ways to react to a post. A person has at most one reaction on a post. */
public final class Reactions {
    public static final String DEFAULT = "LIKE";
    public static final List<String> TYPES = List.of("LIKE", "LOVE", "CELEBRATE", "SUPPORT", "INSIGHT", "LAUGH");

    private Reactions() {}

    public static boolean valid(String type) {
        return type != null && TYPES.contains(type);
    }

    /** A saved reaction, where reactions saved before there were types are plain likes. */
    public static String of(String saved) {
        return saved == null || saved.isBlank() ? DEFAULT : saved;
    }
}
