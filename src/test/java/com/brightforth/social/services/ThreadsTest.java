package com.brightforth.social.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ThreadsTest {
    @Test
    void aReplyToTheFirstCommentRootsAtTheFirstComment() {
        assertEquals("c1", Threads.rootFor("c1", null));
        assertEquals("c1", Threads.rootFor("c2", "c1"));
        assertEquals("c3", Threads.rootFor("c3", ""));
    }

    @Test
    void removingAReplyRemovesWhatIsBelowItAndNothingElse() {
        Map<String, String> parentOf = new HashMap<>();
        parentOf.put("a", "top");
        parentOf.put("b", "top");
        parentOf.put("a1", "a");
        parentOf.put("a2", "a");
        parentOf.put("a11", "a1");
        assertEquals(Set.of("a", "a1", "a2", "a11"), Threads.subtree(parentOf, "a"));
        assertEquals(Set.of("a1", "a11"), Threads.subtree(parentOf, "a1"));
        assertEquals(Set.of("b"), Threads.subtree(parentOf, "b"));
    }

    @Test
    void aLoopInBadDataDoesNotHang() {
        Map<String, String> parentOf = new HashMap<>();
        parentOf.put("x", "y");
        parentOf.put("y", "x");
        assertEquals(Set.of("x", "y"), Threads.subtree(parentOf, "x"));
    }
}
