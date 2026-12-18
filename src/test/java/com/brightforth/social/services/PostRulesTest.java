package com.brightforth.social.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PostRulesTest {
    @Test
    void anOrdinaryPostPasses() {
        assertNull(PostRules.check("Our borehole is finished", List.of(), false, null));
        assertNull(PostRules.check("", List.of("image", "gif"), false, null));
        assertNull(PostRules.check("", List.of("video"), false, null));
    }

    @Test
    void anEmptyPostIsRefusedButAShareCanBeEmpty() {
        assertNotNull(PostRules.check("  ", List.of(), false, null));
        assertNull(PostRules.check("", List.of(), true, null));
    }

    @Test
    void oneVideoOrFourPicturesButNotMixed() {
        assertNotNull(PostRules.check("x", List.of("video", "video"), false, null));
        assertNotNull(PostRules.check("x", List.of("video", "image"), false, null));
        assertNotNull(PostRules.check("x", List.of("image", "image", "image", "image", "gif"), false, null));
        assertNull(PostRules.check("x", List.of("image", "image", "image", "gif"), false, null));
    }

    @Test
    void aBackgroundNeedsShortWordsAndNothingElse() {
        assertNull(PostRules.check("Hello", List.of(), false, "dusk-dots"));
        assertNotNull(PostRules.check("Hello", List.of(), false, "not-a-background"));
        assertNotNull(PostRules.check("Hello", List.of("image"), false, "dusk-dots"));
        assertNotNull(PostRules.check("Hello", List.of(), true, "dusk-dots"));
        assertNotNull(PostRules.check("", List.of(), false, "dusk-dots"));
        assertNull(PostRules.check("a".repeat(Backgrounds.MOST_CHARACTERS), List.of(), false, "paper-lines"));
        assertNotNull(PostRules.check("a".repeat(Backgrounds.MOST_CHARACTERS + 1), List.of(), false, "paper-lines"));
    }

    @Test
    void emojiCountAsOneCharacterEach() {
        String words = "\uD83D\uDE00".repeat(Backgrounds.MOST_CHARACTERS);
        assertNull(PostRules.check(words, List.of(), false, "cream-dots"));
    }

    @Test
    void kindsComeFromTheContentType() {
        assertEquals("gif", PostRules.kindOf("image/gif"));
        assertEquals("image", PostRules.kindOf("image/webp"));
        assertEquals("video", PostRules.kindOf("video/mp4"));
        assertNull(PostRules.kindOf("application/pdf"));
        assertNull(PostRules.kindOf(null));
    }

    @Test
    void everyBackgroundIsKnownOnceAndReactionsAreValid() {
        assertEquals(Backgrounds.IDS.size(), Backgrounds.IDS.stream().distinct().count());
        assertTrue(Backgrounds.valid("midnight-grid"));
        assertFalse(Backgrounds.valid(null));
        assertTrue(Reactions.valid("LOVE"));
        assertFalse(Reactions.valid("love"));
        assertEquals("LIKE", Reactions.of(null));
        assertEquals("LAUGH", Reactions.of("LAUGH"));
    }
}
