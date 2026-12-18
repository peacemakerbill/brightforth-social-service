package com.brightforth.social.models;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/** A post someone saved to read again. Only the person who saved it can see it. */
@Document("bookmarks")
@CompoundIndex(name = "one_bookmark", def = "{'userId': 1, 'postId': 1}", unique = true)
public class Bookmark {
    @Id public String id;
    public String userId;
    public String postId;
    public Instant createdAt = Instant.now();

    public Bookmark() {}
}
