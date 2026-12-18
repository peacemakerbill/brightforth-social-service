package com.brightforth.social.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class NamesTest {
    private final AtomicLong clock = new AtomicLong(1_000);
    private final AtomicInteger calls = new AtomicInteger();
    private final Map<String, String> directory = new HashMap<>(Map.of("u1", "Amina Otieno"));
    private boolean down;

    private Names names() {
        return new Names(id -> {
            calls.incrementAndGet();
            if (down) throw new IllegalStateException("auth service unavailable");
            String n = directory.get(id);
            return n == null ? null : Map.of("name", n);
        }, clock::get);
    }

    @Test
    void remembersANameForTenMinutes() {
        Names n = names();
        assertEquals("Amina Otieno", n.name("u1"));
        assertEquals("Amina Otieno", n.name("u1"));
        assertEquals(1, calls.get());
        clock.addAndGet(9 * 60_000L);
        n.name("u1");
        assertEquals(1, calls.get());
        clock.addAndGet(2 * 60_000L);
        n.name("u1");
        assertEquals(2, calls.get());
    }

    @Test
    void anUnknownUserGetsANeutralNameThatIsNotRemembered() {
        Names n = names();
        assertEquals(Names.UNKNOWN, n.name("nobody"));
        directory.put("nobody", "Late Joiner");
        assertEquals("Late Joiner", n.name("nobody"));
    }

    @Test
    void aStaleNameBeatsNoNameWhenTheAuthServiceIsDown() {
        Names n = names();
        n.name("u1");
        clock.addAndGet(11 * 60_000L);
        down = true;
        assertEquals("Amina Otieno", n.name("u1"));
        assertEquals(Names.UNKNOWN, n.name("u2"));
    }

    @Test
    void aMissingIdNeverCallsTheAuthService() {
        Names n = names();
        assertEquals(Names.UNKNOWN, n.name(null));
        assertEquals(Names.UNKNOWN, n.name(" "));
        assertEquals(0, calls.get());
    }
}
