package com.brightforth.social.models;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("comment_likes")
@CompoundIndex(name = "one_like", def = "{'commentId': 1, 'userId': 1}", unique = true)
public class CommentLike {
    @Id public String id;
    public String commentId;
    public String userId;
    public Instant createdAt = Instant.now();

    public CommentLike() {}
}
