package com.brightforth.social.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class NamesUsernameTest {
    private final AtomicLong clock = new AtomicLong(1_000);
    private final AtomicInteger calls = new AtomicInteger();

    private Names names() {
        return new Names(id -> {
            calls.incrementAndGet();
            return switch (id) {
                case "u1" -> Map.of("name", "Amina Otieno", "username", "amina.o");
                case "u2" -> Map.of("name", "No Handle");
                default -> null;
            };
        }, clock::get);
    }

    @Test
    void theUsernameComesWithTheNameFromOneCall() {
        Names n = names();
        assertEquals("Amina Otieno", n.name("u1"));
        assertEquals("amina.o", n.username("u1"));
        assertEquals(1, calls.get());
    }

    @Test
    void aPersonWithoutAUsernameOrUnknownGivesNull() {
        Names n = names();
        assertNull(n.username("u2"));
        assertNull(n.username("nobody"));
        assertNull(n.username(null));
        assertEquals("No Handle", n.name("u2"));
    }
}
