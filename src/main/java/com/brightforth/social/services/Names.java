package com.brightforth.social.services;

import com.brightforth.social.clients.AuthClient;
import com.brightforth.social.clients.HttpClients;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Turns a user id into the name people know them by, and into their username. Both come from the auth service and are
 * remembered for ten minutes, so a feed of twenty posts does not become twenty calls. If the auth service cannot be
 * reached, the post still shows, with a neutral name that is not remembered.
 */
@Service
public class Names {
    static final String UNKNOWN = "Brightforth member";
    private static final long KEEP_MILLIS = Duration.ofMinutes(10).toMillis();
    private static final int MOST = 5000;

    private record Known(String name, String username, long at) {}

    private final Function<String, Map<String, Object>> lookup;
    private final LongSupplier now;
    private final ConcurrentHashMap<String, Known> cache = new ConcurrentHashMap<>();

    @Autowired
    public Names(@Value("${AUTH_SERVICE_URL:http://localhost:9101}") String authUrl, @Value("${internal.api-key}") String key) {
        AuthClient auth = HttpClients.internal(AuthClient.class, authUrl, key, Duration.ofSeconds(3));
        this.lookup = auth::user;
        this.now = System::currentTimeMillis;
    }

    Names(Function<String, Map<String, Object>> lookup, LongSupplier now) {
        this.lookup = lookup;
        this.now = now;
    }

    public String name(String userId) {
        Known k = find(userId);
        return k == null ? UNKNOWN : k.name();
    }

    /** The username, or null when the person has none or cannot be looked up right now. */
    public String username(String userId) {
        Known k = find(userId);
        return k == null || k.username() == null || k.username().isBlank() ? null : k.username();
    }

    private Known find(String userId) {
        if (userId == null || userId.isBlank()) return null;
        Known k = cache.get(userId);
        if (k != null && now.getAsLong() - k.at() < KEEP_MILLIS) return k;
        try {
            Map<String, Object> u = lookup.apply(userId);
            Object n = u == null ? null : u.get("name");
            if (n instanceof String s && !s.isBlank()) {
                Object handle = u.get("username");
                Known fresh = new Known(s, handle instanceof String h ? h : null, now.getAsLong());
                if (cache.size() >= MOST) cache.clear();
                cache.put(userId, fresh);
                return fresh;
            }
        } catch (RuntimeException e) {
            // The auth service is busy or the user is gone. A stale name is better than none.
            if (k != null) return k;
        }
        return null;
    }
}
