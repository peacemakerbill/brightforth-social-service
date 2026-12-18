package com.brightforth.social.models;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A post. Kind is UPDATE for an ordinary post, REPOST for a plain share of another post (no words of its own), and QUOTE
 * for a share with the person's own words added. Shares point at the post they share in [repostOf].
 */
@Document("posts")
@CompoundIndexes({
    @CompoundIndex(name = "by_original", def = "{'repostOf': 1, 'kind': 1}", sparse = true),
    @CompoundIndex(name = "by_author", def = "{'authorId': 1, 'createdAt': -1}")
})
public class Post {
    @Id public String id;
    public String authorId;
    public String kind;
    public String text;
    public List<String> media = List.of();
    public String background;
    public String repostOf;
    public Instant createdAt = Instant.now();
    public Instant editedAt;

    public Post() {}
}
