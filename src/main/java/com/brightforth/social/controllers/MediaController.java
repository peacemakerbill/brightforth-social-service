package com.brightforth.social.controllers;

import com.brightforth.social.services.Images;
import java.io.IOException;
import java.security.Principal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Pictures for posts and campaigns. A signed-in person uploads one, gets an id back, and puts the id on a post or a
 * campaign. Anyone with the id can view the picture, the way a picture on a public page can be seen by its address.
 */
@RestController
@RequestMapping("/api/v1/media")
public class MediaController {
    static final String COLLECTION = "media";
    private static final int UPLOADS_PER_HOUR = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MongoTemplate mongo;

    public MediaController(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @PostMapping
    public Map<String, Object> upload(Principal me, @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a picture to upload");
        if (file.getSize() > Images.MAX_BYTES) throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "That picture is bigger than 5 MB");
        byte[] bytes = file.getBytes();
        String type = Images.type(bytes);
        if (type == null) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Upload a JPEG, PNG, GIF or WebP picture");
        long recent = mongo.count(Query.query(Criteria.where("ownerId").is(me.getName())
                .and("createdAt").gt(Date.from(Instant.now().minus(Duration.ofHours(1))))), COLLECTION);
        if (recent >= UPLOADS_PER_HOUR) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many uploads. Try again later");
        byte[] raw = new byte[16];
        RANDOM.nextBytes(raw);
        String id = HexFormat.of().formatHex(raw);
        mongo.insert(new Document("_id", id).append("ownerId", me.getName()).append("type", type)
                .append("size", bytes.length).append("data", new Binary(bytes)).append("createdAt", new Date()), COLLECTION);
        return Map.of("id", id, "url", "/api/v1/media/" + id);
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> view(@PathVariable String id) {
        if (!Images.isId(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        Document d = mongo.findById(id, Document.class, COLLECTION);
        if (d == null || !(d.get("data") instanceof Binary data)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.getString("type")))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .header("Cross-Origin-Resource-Policy", "cross-origin")
                .body(data.getData());
    }
}
