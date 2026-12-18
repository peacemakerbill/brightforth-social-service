package com.brightforth.social.services;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reply threads. A reply points at the comment it answers, and every comment in a thread also knows the first one. */
public final class Threads {
    private Threads() {}

    /** The first comment of a thread, for a new reply to a comment whose own root is [parentRoot] (null if it is the first). */
    public static String rootFor(String parentId, String parentRoot) {
        return parentRoot == null || parentRoot.isBlank() ? parentId : parentRoot;
    }

    /** A comment and everything below it. [parentOf] maps each comment id in the thread to the id it answers (null for the first). */
    public static Set<String> subtree(Map<String, String> parentOf, String start) {
        Map<String, List<String>> children = new HashMap<>();
        parentOf.forEach((id, parent) -> {
            if (parent != null) children.computeIfAbsent(parent, k -> new ArrayList<>()).add(id);
        });
        Set<String> out = new HashSet<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            String id = queue.poll();
            if (!out.add(id)) continue;
            queue.addAll(children.getOrDefault(id, List.of()));
        }
        return out;
    }
}
