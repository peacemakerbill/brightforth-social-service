package com.brightforth.social.models;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

/** A comment on a post, or a reply to another comment. Replies know the comment they answer and the first comment of the thread. */
@Document("comments")
@CompoundIndexes({
    @CompoundIndex(name = "by_post", def = "{'postId': 1, 'parentId': 1, 'createdAt': -1}"),
    @CompoundIndex(name = "by_thread", def = "{'rootId': 1, 'createdAt': 1}", sparse = true)
})
public class Comment {
    @Id public String id;
    public String postId;
    public String authorId;
    public String text;
    public String parentId;
    public String rootId;
    public String media;
    public Instant createdAt = Instant.now();
    public Instant editedAt;

    public Comment() {}
}
