package com.brightforth.social.models;

import java.time.Instant;
import org.springframework.data.annotation.Id;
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
