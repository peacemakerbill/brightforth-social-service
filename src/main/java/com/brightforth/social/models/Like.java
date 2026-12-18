package com.brightforth.social.models;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/** A person's reaction to a post. The type is empty on reactions saved before there were types, and those are likes. */
@Document("likes")
@CompoundIndex(name = "one_like", def = "{'postId': 1, 'userId': 1}", unique = true)
public class Like {
    @Id public String id;
    public String postId;
    public String userId;
    public String type;
    public Instant createdAt = Instant.now();

    public Like() {}
}
