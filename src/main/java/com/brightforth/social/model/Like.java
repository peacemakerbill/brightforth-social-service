package com.brightforth.social.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("likes")
@CompoundIndex(name = "one_like", def = "{'postId': 1, 'userId': 1}", unique = true)
public class Like {
    @Id public String id;
    public String postId;
    public String userId;
    public Instant createdAt = Instant.now();

    public Like() {}
}
