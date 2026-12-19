package com.brightforth.social.controllers;

import com.brightforth.social.models.Profile;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** For the auth service, which adds each person's pictures to what the other services see. Reached with the shared service key only. */
@RestController
public class InternalProfiles {
    private static final int MOST = 100;

    private final MongoTemplate mongo;

    public InternalProfiles(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** Takes {"ids": [...]}. Answers one entry for each person who has a picture; people without any are left out. */
    @PostMapping("/internal/profiles/pictures")
    public Map<String, Map<String, String>> pictures(@RequestBody Map<String, List<String>> request) {
        List<String> ids = request.getOrDefault("ids", List.of()).stream()
                .filter(id -> id != null && !id.isBlank()).distinct().limit(MOST).toList();
        Map<String, Map<String, String>> out = new HashMap<>();
        if (ids.isEmpty()) return out;
        for (Profile p : mongo.find(Query.query(Criteria.where("_id").in(ids)), Profile.class)) {
            Map<String, String> m = new HashMap<>();
            if (p.avatarUrl != null && !p.avatarUrl.isBlank()) m.put("avatarUrl", p.avatarUrl);
            if (p.coverUrl != null && !p.coverUrl.isBlank()) m.put("coverUrl", p.coverUrl);
            if (!m.isEmpty()) out.put(p.id, m);
        }
        return out;
    }
}
