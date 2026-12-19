package com.brightforth.social.services;

import com.brightforth.social.clients.HttpClients;
import com.brightforth.social.clients.PeopleClient;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Asks the auth service for a page of people, the ones closest to the person asking first. */
@Service
public class Nearby {
    private final PeopleClient client;

    public Nearby(@Value("${AUTH_SERVICE_URL:http://localhost:9101}") String authUrl, @Value("${internal.api-key}") String key) {
        this.client = HttpClients.internal(PeopleClient.class, authUrl, key, Duration.ofSeconds(5));
    }

    public List<Map<String, Object>> page(String viewerId, Collection<String> exclude, int limit, int offset) {
        return client.nearby(Map.of("viewerId", viewerId, "exclude", List.copyOf(exclude), "limit", limit, "offset", offset));
    }
}
