package com.brightforth.social.controllers;

import com.brightforth.social.services.Images;
import com.brightforth.social.services.UploadLimit;
import com.brightforth.social.services.Videos;
import com.brightforth.social.storage.Storage;
import com.brightforth.social.storage.StoredFile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.security.Principal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Date;
import java.util.HexFormat;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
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
 * Pictures and videos for posts, comments, campaigns and profiles. A signed-in person uploads one, gets an id back, and puts the id on a post, a
 * campaign or a profile. Anyone with the id can view the picture, the way a picture on a public page can be seen by its address.
 *
 * The picture itself is a file in the storage folder (see the Storage tab of the console), and the database keeps who
 * uploaded it and where it is. Pictures uploaded before files were used are still in the database and are still served.
 */
@RestController
@RequestMapping("/api/v1/media")
public class MediaController {
    static final String COLLECTION = "media";
    private static final int UPLOADS_PER_HOUR = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MongoTemplate mongo;
    private final Storage storage;
    private final UploadLimit limit;

    public MediaController(MongoTemplate mongo, Storage storage, UploadLimit limit) {
        this.limit = limit;
        this.mongo = mongo;
        this.storage = storage;
    }

    @PostMapping
    public Map<String, Object> upload(Principal me, @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a picture or a video to upload");
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(32);
        }
        String video = Videos.type(head);
        String image = video == null ? Images.type(head) : null;
        if (video == null && image == null) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Upload a JPEG, PNG, GIF or WebP picture, or an MP4, MOV or WebM video");
        }
        String type = video != null ? video : image;
        long most = video != null ? limit.bytes(Videos.MAX_BYTES) : limit.bytes(Images.MAX_BYTES);
        if (file.getSize() > most) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,
                    (video != null ? "That video is bigger than " : "That picture is bigger than ") + UploadLimit.say(most));
        }
        long recent = mongo.count(Query.query(Criteria.where("ownerId").is(me.getName())
                .and("createdAt").gt(Date.from(Instant.now().minus(Duration.ofHours(1))))), COLLECTION);
        if (recent >= UPLOADS_PER_HOUR) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many uploads. Try again later");
        byte[] raw = new byte[16];
        RANDOM.nextBytes(raw);
        String id = HexFormat.of().formatHex(raw);
        String name = id + "." + (video != null ? Videos.extension(type) : extension(type));
        StoredFile saved;
        if (video != null) {
            try (InputStream in = file.getInputStream()) {
                saved = storage.store(in, "media/" + YearMonth.now(), name, most);
            }
        } else {
            saved = storage.store(file.getBytes(), "media/" + YearMonth.now(), name);
        }
        try {
            mongo.insert(new Document("_id", id).append("ownerId", me.getName()).append("type", type)
                    .append("size", saved.size()).append("path", saved.relativePath()).append("sha256", saved.sha256())
                    .append("createdAt", new Date()), COLLECTION);
        } catch (RuntimeException e) {
            storage.delete(saved.relativePath());
            throw e;
        }
        return Map.of("id", id, "url", "/api/v1/media/" + id, "type", type);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Resource> view(@PathVariable String id) {
        if (!Images.isId(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        Document d = mongo.findById(id, Document.class, COLLECTION);
        if (d == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        Resource body;
        if (d.getString("path") != null) {
            Path file = storage.open(d.getString("path"));
            if (file == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "That picture is no longer in storage");
            body = new FileSystemResource(file);
        } else if (d.get("data") instanceof Binary data) {
            body = new ByteArrayResource(data.getData());
        } else {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.getString("type")))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .header("Cross-Origin-Resource-Policy", "cross-origin")
                .body(body);
    }

    private static String extension(String type) {
        return switch (type) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/gif" -> "gif";
            default -> "webp";
        };
    }
}
