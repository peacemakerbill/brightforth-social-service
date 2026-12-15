package com.brightforth.social.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("follows")
@CompoundIndex(name = "one_follow", def = "{'followerId': 1, 'followeeId': 1}", unique = true)
public class Follow {
    @Id public String id;
    public String followerId;
    public String followeeId;
    public Instant createdAt = Instant.now();

    public Follow() {}
}
