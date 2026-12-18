package com.brightforth.social.controllers;

import com.brightforth.social.models.Comment;
import com.brightforth.social.models.Follow;
import com.brightforth.social.models.Like;
import com.brightforth.social.models.Post;
import com.brightforth.social.models.Profile;
import com.brightforth.social.models.Report;
import com.brightforth.social.models.Review;
import com.brightforth.social.services.Images;
import com.brightforth.social.services.Names;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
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

    private static final int PAGE = 20;
    private static final java.util.regex.Pattern AVATAR = java.util.regex.Pattern.compile("/api/v1/media/[a-f0-9]{24,32}|https://\\S{1,480}");
    private static final int MOST_PICTURES = 4;

    private final MongoTemplate mongo;
    private final Names names;

    public SocialController(MongoTemplate mongo, Names names) {
        this.mongo = mongo;
        this.names = names;
    }

    @GetMapping("/profiles/{userId}")
    public Map<String, Object> profile(@PathVariable String userId) {
        Profile p = mongo.findById(userId, Profile.class);
        if (p == null) { p = new Profile(); p.id = userId; }
        Map<String, Object> out = new HashMap<>();
        out.put("profile", p);
        out.put("name", names.name(userId));
        out.put("posts", mongo.count(Query.query(Criteria.where("authorId").is(userId)), Post.class));
        out.put("followers", mongo.count(Query.query(Criteria.where("followeeId").is(userId)), Follow.class));
        out.put("following", mongo.count(Query.query(Criteria.where("followerId").is(userId)), Follow.class));
        return out;
    }

    @PutMapping("/profiles/me")
    public Profile saveProfile(Principal me, @Valid @RequestBody ProfileBody b) {
        Profile p = new Profile();
        p.id = me.getName(); p.headline = b.headline(); p.bio = b.bio(); p.location = b.location();
        String avatar = b.avatarUrl() == null ? "" : b.avatarUrl().trim();
        if (!avatar.isEmpty() && !AVATAR.matcher(avatar).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a picture you uploaded here, or a link that starts with https://");
        }
        p.avatarUrl = avatar.isEmpty() ? null : avatar;
        p.skills = b.skills() == null ? List.of() : b.skills();
        return mongo.save(p);
    }

    /** Everyone's posts, or with scope=following only the posts of people you follow and your own. Newest first. */
    @GetMapping("/feed")
    public List<Map<String, Object>> feed(Principal me, @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "all") String scope) {
        Query q = new Query();
        if ("following".equals(scope)) {
            List<String> ids = Stream.concat(Stream.of(me.getName()), myFollowing(me).stream()).toList();
            q.addCriteria(Criteria.where("authorId").in(ids));
        }
        return pageOf(q, page, me);
    }

    @GetMapping("/users/{userId}/posts")
    public List<Map<String, Object>> postsOf(Principal me, @PathVariable String userId, @RequestParam(defaultValue = "0") int page) {
        return pageOf(Query.query(Criteria.where("authorId").is(userId)), page, me);
    }

    private List<Map<String, Object>> pageOf(Query q, int page, Principal me) {
        q.with(Sort.by(Sort.Direction.DESC, "createdAt")).skip((long) PAGE * Math.max(page, 0)).limit(PAGE);
        return mongo.find(q, Post.class).stream().map(p -> view(p, me.getName())).toList();
    }

    @PostMapping("/posts")
    public Map<String, Object> create(Principal me, @Valid @RequestBody PostBody b) {
        Post p = new Post();
        p.authorId = me.getName(); p.text = b.text(); p.kind = b.kind() == null ? "UPDATE" : b.kind();
        p.media = pictures(b.media(), me.getName());
        return view(mongo.insert(p), me.getName());
    }

    /** Only pictures this person uploaded, at most four, each once. */
    private List<String> pictures(List<String> ids, String owner) {
        if (ids == null || ids.isEmpty()) return List.of();
        List<String> clean = List.copyOf(new LinkedHashSet<>(ids));
        if (clean.size() > MOST_PICTURES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A post can have up to " + MOST_PICTURES + " pictures");
        if (!clean.stream().allMatch(Images::isId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That picture is not valid");
        long found = mongo.count(Query.query(Criteria.where("_id").in(clean).and("ownerId").is(owner)), MediaController.COLLECTION);
        if (found != clean.size()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload the picture again, then add it to the post");
        return clean;
    }

    @PutMapping("/posts/{id}")
    public Map<String, Object> edit(Principal me, @PathVariable String id, @Valid @RequestBody TextBody b) {
        long n = mongo.updateFirst(Query.query(Criteria.where("_id").is(id).and("authorId").is(me.getName())),
                new Update().set("text", b.text()).set("editedAt", Instant.now()), Post.class).getMatchedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found");
        return view(post(id), me.getName());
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
    public List<Map<String, Object>> comments(@PathVariable String id) {
        return mongo.find(Query.query(Criteria.where("postId").is(id)).with(Sort.by("createdAt")).limit(200), Comment.class)
                .stream().map(this::commentView).toList();
    }

    /** The person who wrote the comment, or the author of the post it is on, can remove it. */
    @DeleteMapping("/posts/{id}/comments/{commentId}")
    public void deleteComment(Principal me, @PathVariable String id, @PathVariable String commentId) {
        Comment c = mongo.findById(commentId, Comment.class);
        if (c == null || !id.equals(c.postId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found");
        if (!me.getName().equals(c.authorId) && !me.getName().equals(post(id).authorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only remove your own comments or comments on your posts");
        }
        mongo.remove(Query.query(Criteria.where("_id").is(commentId)), Comment.class);
    }

    @PostMapping("/posts/{id}/comments")
    public Map<String, Object> comment(Principal me, @PathVariable String id, @Valid @RequestBody TextBody b) {
        post(id);
        Comment c = new Comment();
        c.postId = id; c.authorId = me.getName(); c.text = b.text();
        return commentView(mongo.insert(c));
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
        out.put("id", p.id); out.put("authorId", p.authorId); out.put("authorName", names.name(p.authorId)); out.put("kind", p.kind);
        out.put("text", p.text); out.put("media", p.media); out.put("createdAt", p.createdAt);
        if (p.editedAt != null) out.put("editedAt", p.editedAt);
        out.put("likes", mongo.count(Query.query(Criteria.where("postId").is(p.id)), Like.class));
        out.put("comments", mongo.count(Query.query(Criteria.where("postId").is(p.id)), Comment.class));
        out.put("liked", mongo.exists(likeOf(p.id, viewer), Like.class));
        return out;
    }

    private Map<String, Object> commentView(Comment c) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", c.id); out.put("postId", c.postId); out.put("authorId", c.authorId);
        out.put("authorName", names.name(c.authorId)); out.put("text", c.text); out.put("createdAt", c.createdAt);
        return out;
    }
}
