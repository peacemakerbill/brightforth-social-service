package com.brightforth.social.model;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("reports")

public class Report {
    @Id public String id;
    public String reporterId;
    public String targetType;
    public String targetId;
    public String reason;
    public Instant createdAt = Instant.now();

    public Report() {}
}
