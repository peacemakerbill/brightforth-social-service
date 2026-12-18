package com.brightforth.social.models;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("posts")

public class Post {
    @Id public String id;
    public String authorId;
    public String kind;
    public String text;
    public List<String> media = List.of();
    public Instant createdAt = Instant.now();
    public Instant editedAt;

    public Post() {}
}
