package com.brightforth.social.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ImagesTest {
    private static byte[] pad(int... head) {
        byte[] b = new byte[32];
        for (int i = 0; i < head.length; i++) b[i] = (byte) head[i];
        return b;
    }

    @Test
    void recognisesTheFourPictureFormatsByTheirBytes() {
        assertEquals("image/jpeg", Images.type(pad(0xFF, 0xD8, 0xFF, 0xE0)));
        assertEquals("image/png", Images.type(pad(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)));
        assertEquals("image/gif", Images.type(pad('G', 'I', 'F', '8', '9', 'a')));
        assertEquals("image/webp", Images.type(pad('R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P')));
    }

    @Test
    void refusesWhatIsNotAPictureWhateverItIsCalled() {
        assertNull(Images.type("<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)));
        assertNull(Images.type("<svg xmlns='http://www.w3.org/2000/svg'></svg>".getBytes(StandardCharsets.UTF_8)));
        assertNull(Images.type(pad('R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E')));
        assertNull(Images.type(new byte[4]));
        assertNull(Images.type(null));
    }

    @Test
    void anIdIsExactly32LowerCaseHexCharacters() {
        assertTrue(Images.isId("0123456789abcdef0123456789abcdef"));
        assertFalse(Images.isId("0123456789ABCDEF0123456789ABCDEF"));
        assertFalse(Images.isId("0123456789abcdef0123456789abcde"));
        assertFalse(Images.isId("../../etc/passwd-0123456789abcdef"));
        assertFalse(Images.isId(null));
    }
}
