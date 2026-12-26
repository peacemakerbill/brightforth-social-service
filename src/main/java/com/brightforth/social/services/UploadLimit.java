package com.brightforth.social.services;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The largest file people may post or send. An administrator sets it on the dashboard, the auth service keeps it,
 * and this service asks for it at most every half minute. If the auth service cannot be reached, the last answer
 * is used, or 60 MB before there has been one.
 */
@Component
public class UploadLimit {
    private static final long MB = 1024 * 1024;
    private static final long CACHE_MILLIS = 30_000;
    private static final Pattern NUMBER = Pattern.compile("\"maxMb\"\\s*:\\s*(\\d{1,4})");

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final URI address;
    private volatile long bytes = 60 * MB;
    private volatile long readAt;

    public UploadLimit(@Value("${AUTH_SERVICE_URL:http://localhost:9101}") String authUrl) {
        this.address = URI.create(authUrl.replaceAll("/+$", "") + "/api/v1/auth/upload-limit");
    }

    public long bytes() {
        long now = System.currentTimeMillis();
        if (now - readAt < CACHE_MILLIS) return bytes;
        readAt = now;
        try {
            HttpResponse<String> said = http.send(HttpRequest.newBuilder(address).timeout(Duration.ofSeconds(3)).build(),
                    HttpResponse.BodyHandlers.ofString());
            Matcher m = NUMBER.matcher(said.body());
            if (said.statusCode() == 200 && m.find()) {
                bytes = Math.max(1, Math.min(200, Long.parseLong(m.group(1)))) * MB;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (java.io.IOException e) {
            // The last answer stays in use.
        }
        return bytes;
    }

    /** The smaller of the administrator's limit and what this kind of file can take anyway. */
    public long bytes(long ownMost) {
        return Math.min(bytes(), ownMost);
    }

    public static String say(long bytes) {
        return (bytes / MB) + " MB";
    }
}
