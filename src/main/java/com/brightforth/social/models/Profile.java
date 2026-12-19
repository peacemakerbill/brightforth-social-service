package com.brightforth.social.models;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("profiles")

public class Profile {
    @Id public String id;
    public String headline;
    public String bio;
    public String location;
    public String avatarUrl;
    /** The wide picture across the top of the profile. */
    public String coverUrl;
    public List<String> skills = List.of();
    public Instant createdAt = Instant.now();

    public Profile() {}
}
