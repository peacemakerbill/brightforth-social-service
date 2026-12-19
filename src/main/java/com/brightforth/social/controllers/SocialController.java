package com.brightforth.social.controllers;

import com.brightforth.social.models.Bookmark;
import com.brightforth.social.models.Comment;
import com.brightforth.social.models.CommentLike;
import com.brightforth.social.models.Follow;
import com.brightforth.social.models.Like;
import com.brightforth.social.models.Post;
import com.brightforth.social.models.Profile;
import com.brightforth.social.models.Report;
import com.brightforth.social.models.Review;
import com.brightforth.social.services.Images;
import com.brightforth.social.services.Names;
import com.brightforth.social.services.Nearby;
import com.brightforth.social.services.PostRules;
import com.brightforth.social.services.PostViews;
import com.brightforth.social.services.Reactions;
import com.brightforth.social.services.Threads;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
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
    public record CoverBody(String coverUrl) {}
    public record PostBody(@Size(max = 10000) String text, List<String> media, String background, String repostOf) {}
    public record CommentBody(@Size(max = 4000) String text, String parentId, String media) {}
    public record TextBody(@NotBlank @Size(max = 10000) String text) {}
    public record ReviewBody(@Min(1) @Max(5) int stars, @Size(max = 2000) String text) {}
    public record ReportBody(@NotBlank String targetType, @NotBlank String targetId, @NotBlank @Size(max = 2000) String reason) {}

    private static final int PAGE = 20;
    private static final int TOP_COMMENTS_CONSIDERED = 500;
    private static final java.util.regex.Pattern AVATAR = java.util.regex.Pattern.compile("/api/v1/media/[a-f0-9]{24,32}|https://\\S{1,480}");

    private final MongoTemplate mongo;
    private final Names names;
    private final PostViews views;
    private final Nearby nearby;

    public SocialController(MongoTemplate mongo, Names names, PostViews views, Nearby nearby) {
        this.mongo = mongo;
        this.names = names;
        this.views = views;
        this.nearby = nearby;
    }

    @GetMapping("/profiles/{userId}")
    public Map<String, Object> profile(@PathVariable String userId) {
        Profile p = mongo.findById(userId, Profile.class);
        if (p == null) { p = new Profile(); p.id = userId; }
        Map<String, Object> out = new HashMap<>();
        out.put("profile", p);
        out.put("name", names.name(userId));
        String handle = names.username(userId);
        if (handle != null) out.put("username", handle);
        out.put("posts", mongo.count(Query.query(Criteria.where("authorId").is(userId)), Post.class));
        out.put("followers", mongo.count(Query.query(Criteria.where("followeeId").is(userId)), Follow.class));
        out.put("following", mongo.count(Query.query(Criteria.where("followerId").is(userId)), Follow.class));
        List<String> postIds = mongo.find(Query.query(Criteria.where("authorId").is(userId)).limit(5000), Post.class)
                .stream().map(x -> x.id).toList();
        out.put("likes", postIds.isEmpty() ? 0L : mongo.count(Query.query(Criteria.where("postId").in(postIds)), Like.class));
        return out;
    }

    /** The picture each of these people uses, for the ones who have set one. At most 60 ids. */
    @GetMapping("/profiles/avatars")
    public Map<String, String> avatars(@RequestParam List<String> ids) {
        return views.avatars(ids.stream().limit(60).toList());
    }

    @PutMapping("/profiles/me")
    public Profile saveProfile(Principal me, @Valid @RequestBody ProfileBody b) {
        Profile old = mongo.findById(me.getName(), Profile.class);
        Profile p = new Profile();
        p.id = me.getName(); p.headline = b.headline(); p.bio = b.bio(); p.location = b.location();
        if (old != null) {
            p.coverUrl = old.coverUrl;
            if (old.createdAt != null) p.createdAt = old.createdAt;
        }
        String avatar = b.avatarUrl() == null ? "" : b.avatarUrl().trim();
        if (!avatar.isEmpty() && !AVATAR.matcher(avatar).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a picture you uploaded here, or a link that starts with https://");
        }
        p.avatarUrl = avatar.isEmpty() ? null : avatar;
        p.skills = b.skills() == null ? List.of() : b.skills();
        return mongo.save(p);
    }

    /** Sets or clears the wide picture across the top of the caller's profile. Nothing else on the profile changes. */
    @PutMapping("/profiles/me/cover")
    public Profile saveCover(Principal me, @RequestBody CoverBody b) {
        String cover = b.coverUrl() == null ? "" : b.coverUrl().trim();
        if (!cover.isEmpty() && !AVATAR.matcher(cover).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use a picture you uploaded here, or a link that starts with https://");
        }
        Profile p = mongo.findById(me.getName(), Profile.class);
        if (p == null) { p = new Profile(); p.id = me.getName(); }
        p.coverUrl = cover.isEmpty() ? null : cover;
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
        return views.posts(mongo.find(q, Post.class), me.getName());
    }

    @GetMapping("/posts/{id}")
    public Map<String, Object> one(Principal me, @PathVariable String id) {
        return view(post(id), me.getName());
    }

    /** A new post, a share of another post (repostOf with no words or pictures), or a share with words added (a quote). */
    @PostMapping("/posts")
    public Map<String, Object> create(Principal me, @Valid @RequestBody PostBody b) {
        String text = b.text() == null ? "" : b.text().strip();
        List<String> media = ownedMedia(b.media(), me.getName());
        List<String> kinds = kindsOf(media);
        String background = b.background() == null || b.background().isBlank() ? null : b.background();
        Post original = b.repostOf() == null || b.repostOf().isBlank() ? null : shareable(b.repostOf());
        String problem = PostRules.check(text, kinds, original != null, background);
        if (problem != null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, problem);
        Post p = new Post();
        p.authorId = me.getName();
        p.text = text.isEmpty() ? null : text;
        p.media = media;
        p.background = background;
        p.kind = "UPDATE";
        if (original != null) {
            p.repostOf = original.id;
            boolean plain = text.isEmpty() && media.isEmpty();
            p.kind = plain ? "REPOST" : "QUOTE";
            if (plain) {
                Post earlier = mongo.findOne(Query.query(Criteria.where("authorId").is(me.getName())
                        .and("repostOf").is(original.id).and("kind").is("REPOST")), Post.class);
                if (earlier != null) return view(earlier, me.getName());
            }
        }
        return view(mongo.insert(p), me.getName());
    }

    /** Shares a post as it is. Sharing again does nothing. */
    @PostMapping("/posts/{id}/repost")
    public Map<String, Object> repost(Principal me, @PathVariable String id) {
        return create(me, new PostBody(null, List.of(), null, id));
    }

    @DeleteMapping("/posts/{id}/repost")
    public Map<String, Object> undoRepost(Principal me, @PathVariable String id) {
        Post original = shareable(id);
        mongo.remove(Query.query(Criteria.where("authorId").is(me.getName()).and("repostOf").is(original.id).and("kind").is("REPOST")), Post.class);
        return view(original, me.getName());
    }

    /** The post a share should point at: a share of a share points at the first post. */
    private Post shareable(String id) {
        Post p = post(id);
        if ("REPOST".equals(p.kind) && p.repostOf != null) return post(p.repostOf);
        return p;
    }

    /** Only files this person uploaded, each once. */
    private List<String> ownedMedia(List<String> ids, String owner) {
        if (ids == null || ids.isEmpty()) return List.of();
        List<String> clean = List.copyOf(new LinkedHashSet<>(ids));
        if (clean.size() > PostRules.MOST_PICTURES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A post can have up to " + PostRules.MOST_PICTURES + " pictures");
        if (!clean.stream().allMatch(Images::isId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That file is not valid");
        long found = mongo.count(Query.query(Criteria.where("_id").in(clean).and("ownerId").is(owner)), MediaController.COLLECTION);
        if (found != clean.size()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload the file again, then add it to the post");
        return clean;
    }

    private List<String> kindsOf(List<String> media) {
        Map<String, String> types = views.mediaTypes(media);
        return media.stream().map(id -> {
            String kind = PostRules.kindOf(types.getOrDefault(id, "image/jpeg"));
            return kind == null ? "image" : kind;
        }).toList();
    }

    @PutMapping("/posts/{id}")
    public Map<String, Object> edit(Principal me, @PathVariable String id, @Valid @RequestBody TextBody b) {
        Post p = post(id);
        if (!me.getName().equals(p.authorId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found");
        if ("REPOST".equals(p.kind)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A plain repost has no words to edit");
        String problem = PostRules.check(b.text(), kindsOf(p.media), p.repostOf != null, p.background);
        if (problem != null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, problem);
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), new Update().set("text", b.text().strip()).set("editedAt", Instant.now()), Post.class);
        return view(post(id), me.getName());
    }

    @DeleteMapping("/posts/{id}")
    public void delete(Principal me, @PathVariable String id) {
        long n = mongo.remove(Query.query(Criteria.where("_id").is(id).and("authorId").is(me.getName())), Post.class).getDeletedCount();
        if (n != 1) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found");
        clearAround(id);
    }

    /** What hangs off a post goes with it. Quotes of it stay, and show that the post was removed. */
    private void clearAround(String id) {
        List<String> commentIds = mongo.find(Query.query(Criteria.where("postId").is(id)), Comment.class).stream().map(c -> c.id).toList();
        if (!commentIds.isEmpty()) mongo.remove(Query.query(Criteria.where("commentId").in(commentIds)), CommentLike.class);
        mongo.remove(Query.query(Criteria.where("postId").is(id)), Comment.class);
        mongo.remove(Query.query(Criteria.where("postId").is(id)), Like.class);
        mongo.remove(Query.query(Criteria.where("postId").is(id)), Bookmark.class);
        mongo.remove(Query.query(Criteria.where("repostOf").is(id).and("kind").is("REPOST")), Post.class);
    }

    @PutMapping("/posts/{id}/like")
    public Map<String, Object> like(Principal me, @PathVariable String id) {
        return react(me, id, Reactions.DEFAULT);
    }

    @PutMapping("/posts/{id}/reaction/{type}")
    public Map<String, Object> reaction(Principal me, @PathVariable String id, @PathVariable String type) {
        String t = type.toUpperCase(java.util.Locale.ROOT);
        if (!Reactions.valid(t)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That reaction is not available");
        return react(me, id, t);
    }

    private Map<String, Object> react(Principal me, String id, String type) {
        Post p = post(id);
        mongo.upsert(likeOf(id, me.getName()), new Update().set("type", type).setOnInsert("createdAt", Instant.now()), Like.class);
        return view(p, me.getName());
    }

    @DeleteMapping("/posts/{id}/like")
    public Map<String, Object> unlike(Principal me, @PathVariable String id) {
        Post p = post(id);
        mongo.remove(likeOf(id, me.getName()), Like.class);
        return view(p, me.getName());
    }

    @PutMapping("/posts/{id}/bookmark")
    public Map<String, Object> bookmark(Principal me, @PathVariable String id) {
        Post p = post(id);
        mongo.upsert(Query.query(Criteria.where("userId").is(me.getName()).and("postId").is(id)),
                new Update().setOnInsert("createdAt", Instant.now()), Bookmark.class);
        return view(p, me.getName());
    }

    @DeleteMapping("/posts/{id}/bookmark")
    public Map<String, Object> unbookmark(Principal me, @PathVariable String id) {
        Post p = post(id);
        mongo.remove(Query.query(Criteria.where("userId").is(me.getName()).and("postId").is(id)), Bookmark.class);
        return view(p, me.getName());
    }

    /** The posts this person saved, the most recently saved first. */
    @GetMapping("/bookmarks")
    public List<Map<String, Object>> bookmarks(Principal me, @RequestParam(defaultValue = "0") int page) {
        List<String> ids = mongo.find(Query.query(Criteria.where("userId").is(me.getName()))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")).skip((long) PAGE * Math.max(page, 0)).limit(PAGE), Bookmark.class)
                .stream().map(b -> b.postId).toList();
        if (ids.isEmpty()) return List.of();
        Map<String, Post> found = mongo.find(Query.query(Criteria.where("_id").in(ids)), Post.class).stream()
                .collect(Collectors.toMap(p -> p.id, p -> p));
        return views.posts(ids.stream().map(found::get).filter(p -> p != null).toList(), me.getName());
    }

    /** The first comments on a post. sort is top (liked and answered most), new or old. */
    @GetMapping("/posts/{id}/comments")
    public List<Map<String, Object>> comments(Principal me, @PathVariable String id, @RequestParam(defaultValue = "top") String sort,
                                              @RequestParam(defaultValue = "0") int page) {
        Query q = Query.query(Criteria.where("postId").is(id).and("parentId").is(null));
        int skip = PAGE * Math.max(page, 0);
        if ("top".equals(sort)) {
            q.with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(TOP_COMMENTS_CONSIDERED);
            List<Map<String, Object>> all = views.comments(mongo.find(q, Comment.class), me.getName());
            return all.stream().sorted(Comparator.comparingLong(SocialController::score).reversed()).skip(skip).limit(PAGE).toList();
        }
        q.with(Sort.by("old".equals(sort) ? Sort.Direction.ASC : Sort.Direction.DESC, "createdAt")).skip(skip).limit(PAGE);
        return views.comments(mongo.find(q, Comment.class), me.getName());
    }

    private static long score(Map<String, Object> c) {
        return 2 * ((Number) c.get("likes")).longValue() + ((Number) c.get("replies")).longValue();
    }

    /** Every reply in the thread that starts at this comment, oldest first. */
    @GetMapping("/comments/{id}/replies")
    public List<Map<String, Object>> replies(Principal me, @PathVariable String id) {
        Comment c = comment(id);
        String root = c.rootId == null ? c.id : c.rootId;
        List<Comment> thread = mongo.find(Query.query(Criteria.where("rootId").is(root)).with(Sort.by("createdAt")).limit(300), Comment.class);
        return views.comments(thread, me.getName());
    }

    @PostMapping("/posts/{id}/comments")
    public Map<String, Object> addComment(Principal me, @PathVariable String id, @Valid @RequestBody CommentBody b) {
        post(id);
        String text = b.text() == null ? "" : b.text().strip();
        String media = null;
        if (b.media() != null && !b.media().isBlank()) {
            List<String> owned = ownedMedia(List.of(b.media()), me.getName());
            if (!"image".equals(kindsOf(owned).get(0)) && !"gif".equals(kindsOf(owned).get(0))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A comment can have a picture, not a video");
            }
            media = owned.get(0);
        }
        if (text.isEmpty() && media == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Write a comment, or add a picture");
        Comment c = new Comment();
        c.postId = id;
        c.authorId = me.getName();
        c.text = text;
        c.media = media;
        if (b.parentId() != null && !b.parentId().isBlank()) {
            Comment parent = comment(b.parentId());
            if (!id.equals(parent.postId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found");
            c.parentId = parent.id;
            c.rootId = Threads.rootFor(parent.id, parent.rootId);
        }
        return views.comments(List.of(mongo.insert(c)), me.getName()).get(0);
    }

    @PutMapping("/comments/{id}")
    public Map<String, Object> editComment(Principal me, @PathVariable String id, @Valid @RequestBody TextBody b) {
        Comment c = comment(id);
        if (!me.getName().equals(c.authorId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found");
        if (b.text().strip().length() > 4000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A comment can have up to 4000 characters");
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), new Update().set("text", b.text().strip()).set("editedAt", Instant.now()), Comment.class);
        return views.comments(List.of(comment(id)), me.getName()).get(0);
    }

    /** The person who wrote the comment, or the author of the post it is on, can remove it. Replies to it go with it. */
    @DeleteMapping("/posts/{id}/comments/{commentId}")
    public void deleteComment(Principal me, @PathVariable String id, @PathVariable String commentId) {
        Comment c = mongo.findById(commentId, Comment.class);
        if (c == null || !id.equals(c.postId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found");
        if (!me.getName().equals(c.authorId) && !me.getName().equals(post(id).authorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only remove your own comments or comments on your posts");
        }
        String root = c.rootId == null ? c.id : c.rootId;
        Map<String, String> parentOf = new HashMap<>();
        for (Comment r : mongo.find(Query.query(Criteria.where("rootId").is(root)).limit(1000), Comment.class)) parentOf.put(r.id, r.parentId);
        Set<String> gone = Threads.subtree(parentOf, c.id);
        mongo.remove(Query.query(Criteria.where("_id").in(gone)), Comment.class);
        mongo.remove(Query.query(Criteria.where("commentId").in(gone)), CommentLike.class);
    }

    @PutMapping("/comments/{id}/like")
    public Map<String, Object> likeComment(Principal me, @PathVariable String id) {
        Comment c = comment(id);
        mongo.upsert(Query.query(Criteria.where("commentId").is(id).and("userId").is(me.getName())),
                new Update().setOnInsert("createdAt", Instant.now()), CommentLike.class);
        return views.comments(List.of(c), me.getName()).get(0);
    }

    @DeleteMapping("/comments/{id}/like")
    public Map<String, Object> unlikeComment(Principal me, @PathVariable String id) {
        Comment c = comment(id);
        mongo.remove(Query.query(Criteria.where("commentId").is(id).and("userId").is(me.getName())), CommentLike.class);
        return views.comments(List.of(c), me.getName()).get(0);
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
    public List<Map<String, Object>> reviews(@PathVariable String userId) {
        List<Review> rows = mongo.find(Query.query(Criteria.where("subjectId").is(userId))
                .with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(200), Review.class);
        Map<String, String> avatars = views.avatars(rows.stream().map(r -> r.authorId).collect(Collectors.toSet()));
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (Review r : rows) {
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", r.id);
            m.put("authorId", r.authorId);
            m.put("authorName", names.name(r.authorId));
            if (avatars.get(r.authorId) != null) m.put("authorAvatar", avatars.get(r.authorId));
            m.put("stars", r.stars);
            m.put("text", r.text == null ? "" : r.text);
            m.put("createdAt", r.createdAt);
            out.add(m);
        }
        return out;
    }

    /**
     * People on Brightforth: everyone except you, the people closest to you first (same city, then region, then country).
     * Each person says whether you already follow them. If the auth service cannot answer, the most followed and the newest
     * authors are shown instead.
     */
    @GetMapping("/people/suggested")
    public List<Map<String, Object>> suggested(Principal me, @RequestParam(defaultValue = "12") int limit,
                                               @RequestParam(defaultValue = "0") int offset) {
        int most = Math.max(1, Math.min(limit, 100));
        int from = Math.max(0, offset);
        Set<String> followed = new java.util.HashSet<>(myFollowing(me));
        Set<String> skip = new java.util.HashSet<>();
        skip.add(me.getName());
        List<Map<String, Object>> near;
        try {
            near = nearby.page(me.getName(), skip, most, from);
        } catch (RuntimeException e) {
            near = null;
        }
        if (near != null) return withProfiles(near, followed);
        return from == 0 ? popular(skip, most, followed) : List.of();
    }

    /** The name, username, pictures, headline and follower count of up to 60 people, for lists the app already has ids for. */
    @GetMapping("/people/cards")
    public List<Map<String, Object>> cards(Principal me, @RequestParam List<String> ids) {
        List<Map<String, Object>> basic = new java.util.ArrayList<>();
        for (String id : ids.stream().filter(x -> x != null && !x.isBlank()).distinct().limit(60).toList()) {
            basic.add(Map.of("id", id));
        }
        return withProfiles(basic, new java.util.HashSet<>(myFollowing(me)));
    }

    private List<Map<String, Object>> withProfiles(List<Map<String, Object>> people, Set<String> followed) {
        List<String> ids = people.stream().map(m -> String.valueOf(m.get("id"))).toList();
        if (ids.isEmpty()) return List.of();
        Map<String, Profile> profiles = mongo.find(Query.query(Criteria.where("_id").in(ids)), Profile.class)
                .stream().collect(Collectors.toMap(x -> x.id, x -> x));
        Map<String, Integer> counts = new HashMap<>();
        List<org.bson.Document> pipeline = List.of(
                new org.bson.Document("$match", new org.bson.Document("followeeId", new org.bson.Document("$in", ids))),
                new org.bson.Document("$group", new org.bson.Document("_id", "$followeeId").append("n", new org.bson.Document("$sum", 1))));
        for (org.bson.Document d : mongo.getCollection("follows").aggregate(pipeline)) {
            if (d.get("_id") != null) counts.put(d.get("_id").toString(), ((Number) d.get("n")).intValue());
        }
        List<Map<String, Object>> out = new java.util.ArrayList<>();
        for (Map<String, Object> person : people) {
            String id = String.valueOf(person.get("id"));
            Profile pr = profiles.get(id);
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("id", id);
            Object name = person.get("name");
            m.put("name", name instanceof String s && !s.isBlank() ? s : names.name(id));
            Object handle = person.get("username");
            String username = handle instanceof String h && !h.isBlank() ? h : names.username(id);
            if (username != null) m.put("username", username);
            if (person.get("place") != null) m.put("place", person.get("place"));
            if (pr != null && pr.avatarUrl != null && !pr.avatarUrl.isBlank()) m.put("avatarUrl", pr.avatarUrl);
            if (pr != null && pr.coverUrl != null && !pr.coverUrl.isBlank()) m.put("coverUrl", pr.coverUrl);
            m.put("following", followed.contains(id));
            if (pr != null && pr.headline != null && !pr.headline.isBlank()) m.put("headline", pr.headline);
            m.put("followers", counts.getOrDefault(id, 0));
            out.add(m);
        }
        return out;
    }

    /** The most followed and the newest authors, without you. */
    private List<Map<String, Object>> popular(Set<String> skip, int most, Set<String> followed) {
        Set<String> ids = new LinkedHashSet<>();
        List<org.bson.Document> pipeline = List.of(
                new org.bson.Document("$group", new org.bson.Document("_id", "$followeeId").append("n", new org.bson.Document("$sum", 1))),
                new org.bson.Document("$sort", new org.bson.Document("n", -1)),
                new org.bson.Document("$limit", 60));
        for (org.bson.Document d : mongo.getCollection("follows").aggregate(pipeline)) {
            Object id = d.get("_id");
            if (id != null && !skip.contains(id.toString())) ids.add(id.toString());
        }
        for (Post p : mongo.find(new Query().with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(80), Post.class)) {
            if (p.authorId != null && !skip.contains(p.authorId)) ids.add(p.authorId);
        }
        List<String> picked = ids.stream().limit(most).toList();
        if (picked.isEmpty()) return List.of();
        List<Map<String, Object>> basic = new java.util.ArrayList<>();
        for (String id : picked) basic.add(Map.of("id", id, "name", names.name(id)));
        return withProfiles(basic, followed);
    }

    @PostMapping("/reviews/{userId}")
    public Review review(Principal me, @PathVariable String userId, @Valid @RequestBody ReviewBody b) {
        if (me.getName().equals(userId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot review yourself");
        Review r = new Review();
        r.authorId = me.getName(); r.subjectId = userId; r.stars = b.stars(); r.text = b.text();
        Review old = mongo.findOne(Query.query(Criteria.where("authorId").is(r.authorId).and("subjectId").is(userId)), Review.class);
        if (old == null) return mongo.insert(r);
        old.stars = r.stars; old.text = r.text; old.createdAt = Instant.now();
        return mongo.save(old);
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
        clearAround(id);
    }

    private Post post(String id) {
        Post p = mongo.findById(id, Post.class);
        if (p == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found");
        return p;
    }

    private Comment comment(String id) {
        Comment c = mongo.findById(id, Comment.class);
        if (c == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Comment not found");
        return c;
    }

    private Query likeOf(String postId, String userId) {
        return Query.query(Criteria.where("postId").is(postId).and("userId").is(userId));
    }

    private Map<String, Object> view(Post p, String viewer) {
        return views.posts(List.of(p), viewer).get(0);
    }
}
