package com.brightforth.social.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class VideosTest {
    private static byte[] head(int... values) {
        byte[] b = new byte[32];
        for (int i = 0; i < values.length; i++) b[i] = (byte) values[i];
        return b;
    }

    @Test
    void recognisesMp4AndQuickTimeAndWebm() {
        assertEquals("video/mp4", Videos.type(head(0, 0, 0, 0x20, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm')));
        assertEquals("video/quicktime", Videos.type(head(0, 0, 0, 0x14, 'f', 't', 'y', 'p', 'q', 't', ' ', ' ')));
        assertEquals("video/webm", Videos.type(head(0x1A, 0x45, 0xDF, 0xA3)));
    }

    @Test
    void refusesEverythingElse() {
        assertNull(Videos.type(null));
        assertNull(Videos.type(new byte[4]));
        assertNull(Videos.type(head('G', 'I', 'F', '8', '9', 'a')));
        assertNull(Videos.type(head(0x4D, 0x5A, 0x90, 0)));
    }

    @Test
    void extensionsMatchTheType() {
        assertEquals("mp4", Videos.extension("video/mp4"));
        assertEquals("mov", Videos.extension("video/quicktime"));
        assertEquals("webm", Videos.extension("video/webm"));
    }
}
