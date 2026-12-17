package com.brightforth.social.models;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("comments")

public class Comment {
    @Id public String id;
    public String postId;
    public String authorId;
    public String text;
    public Instant createdAt = Instant.now();

    public Comment() {}
}
