package com.brightforth.social.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("reviews")
@CompoundIndex(name = "one_review", def = "{'authorId': 1, 'subjectId': 1}", unique = true)
public class Review {
    @Id public String id;
    public String authorId;
    public String subjectId;
    public int stars;
    public String text;
    public Instant createdAt = Instant.now();

    public Review() {}
}
