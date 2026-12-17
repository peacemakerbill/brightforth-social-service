package com.brightforth.social.controllers;

import com.brightforth.social.models.Comment;
import com.brightforth.social.models.Follow;
import com.brightforth.social.models.Like;
import com.brightforth.social.models.Post;
import com.brightforth.social.models.Profile;
import com.brightforth.social.models.Report;
import com.brightforth.social.models.Review;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1")
public class SocialController {
    public record ProfileBody(@Size(max = 160) String headline, @Size(max = 3000) String bio, String location,
                              String avatarUrl, List<String> skills) {}
    public record PostBody(@NotBlank @Size(max = 10000) String text, String kind, List<String> media) {}
    public record TextBody(@NotBlank @Size(max = 4000) String text) {}
    public record ReviewBody(@Min(1) @Max(5) int stars, @Size(max = 2000) String text) {}
    public record ReportBody(@NotBlank String targetType, @NotBlank String targetId, @NotBlank @Size(max = 2000) String reason) {}

    private final MongoTemplate mongo;

    public SocialController(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @GetMapping("/profiles/{userId}")
    public Map<String, Object> profile(@PathVariable String userId) {
        Profile p = mongo.findById(userId, Profile.class);
        if (p == null) { p = new Profile(); p.id = userId; }
        Map<String, Object> out = new HashMap<>();
        out.put("profile", p);
        out.put("followers", mongo.count(Query.query(Criteria.where("followeeId").is(userId)), Follow.class));
        out.put("following", mongo.count(Query.query(Criteria.where("followerId").is(userId)), Follow.class));
        return out;
    }

    @PutMapping("/profiles/me")
    public Profile saveProfile(Principal me, @Valid @RequestBody ProfileBody b) {
        Profile p = new Profile();
        p.id = me.getName(); p.headline = b.headline(); p.bio = b.bio(); p.location = b.location();
        p.avatarUrl = b.avatarUrl(); p.skills = b.skills() == null ? List.of() : b.skills();
        return mongo.save(p);
    }

    @GetMapping("/feed")
    public List<Map<String, Object>> feed(Principal me, @RequestParam(defaultValue = "0") int page) {
        Query q = new Query().with(Sort.by(Sort.Direction.DESC, "createdAt")).skip(20L * Math.max(page, 0)).limit(20);
        return mongo.find(q, Post.class).stream().map(p -> view(p, me.getName())).toList();
    }

    @PostMapping("/posts")
    public Map<String, Object> create(Principal me, @Valid @RequestBody PostBody b) {
        Post p = new Post();
        p.authorId = me.getName(); p.text = b.text(); p.kind = b.kind() == null ? "UPDATE" : b.kind();
        p.media = b.media() == null ? List.of() : b.media();
        return view(mongo.insert(p), me.getName());
    }

    @DeleteMapping("/posts/{id}")
    public void delete(Principal me, @PathVariable String id) {
        long n = mongo.remove(Query.query(Criteria.where("_id").is(id).and("authorId").is(me.getName())), Post.class).getDeletedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found");
        mongo.remove(Query.query(Criteria.where("postId").is(id)), Like.class);
        mongo.remove(Query.query(Criteria.where("postId").is(id)), Comment.class);
    }

    @PutMapping("/posts/{id}/like")
    public Map<String, Object> like(Principal me, @PathVariable String id) {
        Post p = post(id);
        if (!mongo.exists(likeOf(id, me.getName()), Like.class)) {
            Like l = new Like();
            l.postId = id; l.userId = me.getName();
            mongo.insert(l);
        }
        return view(p, me.getName());
    }

    @DeleteMapping("/posts/{id}/like")
    public Map<String, Object> unlike(Principal me, @PathVariable String id) {
        Post p = post(id);
        mongo.remove(likeOf(id, me.getName()), Like.class);
        return view(p, me.getName());
    }

    @GetMapping("/posts/{id}/comments")
    public List<Comment> comments(@PathVariable String id) {
        return mongo.find(Query.query(Criteria.where("postId").is(id)).with(Sort.by("createdAt")).limit(200), Comment.class);
    }

    @PostMapping("/posts/{id}/comments")
    public Comment comment(Principal me, @PathVariable String id, @Valid @RequestBody TextBody b) {
        post(id);
        Comment c = new Comment();
        c.postId = id; c.authorId = me.getName(); c.text = b.text();
        return mongo.insert(c);
    }

    @GetMapping("/follows/me/following")
    public List<String> myFollowing(Principal me) {
        return mongo.find(Query.query(Criteria.where("followerId").is(me.getName())).limit(1000), Follow.class)
                .stream().map(f -> f.followeeId).toList();
    }

    @GetMapping("/follows/me/followers")
    public List<String> myFollowers(Principal me) {
        return mongo.find(Query.query(Criteria.where("followeeId").is(me.getName())).limit(1000), Follow.class)
                .stream().map(f -> f.followerId).toList();
    }

    @GetMapping("/follows/{userId}/status")
    public Map<String, Boolean> followStatus(Principal me, @PathVariable String userId) {
        return Map.of("following", mongo.exists(Query.query(Criteria.where("followerId").is(me.getName()).and("followeeId").is(userId)), Follow.class));
    }

    @PutMapping("/follows/{userId}")
    public void follow(Principal me, @PathVariable String userId) {
        if (me.getName().equals(userId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot follow yourself");
        Follow f = new Follow();
        f.followerId = me.getName(); f.followeeId = userId;
        mongo.insert(f);
    }

    @DeleteMapping("/follows/{userId}")
    public void unfollow(Principal me, @PathVariable String userId) {
        mongo.remove(Query.query(Criteria.where("followerId").is(me.getName()).and("followeeId").is(userId)), Follow.class);
    }

    @GetMapping("/reviews/{userId}")
    public List<Review> reviews(@PathVariable String userId) {
        return mongo.find(Query.query(Criteria.where("subjectId").is(userId)).limit(200), Review.class);
    }

    @PostMapping("/reviews/{userId}")
    public Review review(Principal me, @PathVariable String userId, @Valid @RequestBody ReviewBody b) {
        if (me.getName().equals(userId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot review yourself");
        Review r = new Review();
        r.authorId = me.getName(); r.subjectId = userId; r.stars = b.stars(); r.text = b.text();
        return mongo.insert(r);
    }

    @PostMapping("/reports")
    public void report(Principal me, @Valid @RequestBody ReportBody b) {
        Report r = new Report();
        r.reporterId = me.getName(); r.targetType = b.targetType(); r.targetId = b.targetId(); r.reason = b.reason();
        mongo.insert(r);
    }

    @GetMapping("/admin/reports")
    public List<Report> reports() {
        return mongo.find(new Query().with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(200), Report.class);
    }

    @DeleteMapping("/admin/reports/{id}")
    public void dismissReport(@PathVariable String id) {
        mongo.remove(Query.query(Criteria.where("_id").is(id)), Report.class);
    }

    @DeleteMapping("/admin/posts/{id}")
    public void takeDown(@PathVariable String id) {
        mongo.remove(post(id));
    }

    private Post post(String id) {
        Post p = mongo.findById(id, Post.class);
        if (p == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found");
        return p;
    }

    private Query likeOf(String postId, String userId) {
        return Query.query(Criteria.where("postId").is(postId).and("userId").is(userId));
    }

    private Map<String, Object> view(Post p, String viewer) {
        Map<String, Object> out = new HashMap<>();
        out.put("id", p.id); out.put("authorId", p.authorId); out.put("kind", p.kind);
        out.put("text", p.text); out.put("media", p.media); out.put("createdAt", p.createdAt);
        out.put("likes", mongo.count(Query.query(Criteria.where("postId").is(p.id)), Like.class));
        out.put("comments", mongo.count(Query.query(Criteria.where("postId").is(p.id)), Comment.class));
        out.put("liked", mongo.exists(likeOf(p.id, viewer), Like.class));
        return out;
    }
}
