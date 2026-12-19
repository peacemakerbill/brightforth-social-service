package com.brightforth.social.services;

import com.brightforth.social.models.Bookmark;
import com.brightforth.social.models.Comment;
import com.brightforth.social.models.CommentLike;
import com.brightforth.social.models.Like;
import com.brightforth.social.models.Post;
import com.brightforth.social.models.Profile;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Builds what the app shows for posts and comments. Counts are worked out for a whole page in a handful of queries, so a
 * page of twenty posts costs about the same as one.
 */
@Service
public class PostViews {
    static final String MEDIA = "media";

    private final MongoTemplate mongo;
    private final Names names;

    public PostViews(MongoTemplate mongo, Names names) {
        this.mongo = mongo;
        this.names = names;
    }

    /** The content type of each uploaded file id, for the ids that are known. */
    public Map<String, String> mediaTypes(Collection<String> ids) {
        Map<String, String> out = new HashMap<>();
        if (ids.isEmpty()) return out;
        Query q = Query.query(Criteria.where("_id").in(new ArrayList<>(ids)));
        q.fields().include("type");
        for (Document d : mongo.find(q, Document.class, MEDIA)) {
            if (d.getString("type") != null) out.put(String.valueOf(d.get("_id")), d.getString("type"));
        }
        return out;
    }

    /** The picture each person uses, for the ids that have set one. */
    public Map<String, String> avatars(Collection<String> userIds) {
        Map<String, String> out = new HashMap<>();
        List<String> ids = userIds.stream().filter(x -> x != null).distinct().toList();
        if (ids.isEmpty()) return out;
        for (Profile p : mongo.find(Query.query(Criteria.where("_id").in(ids)), Profile.class)) {
            if (p.avatarUrl != null && !p.avatarUrl.isBlank()) out.put(p.id, p.avatarUrl);
        }
        return out;
    }

    public List<Map<String, Object>> posts(List<Post> posts, String viewer) {
        return posts(posts, viewer, true);
    }

    /** With [fullOriginals], the post a plain repost shares comes with its own counts, so it can be reacted to from there. */
    private List<Map<String, Object>> posts(List<Post> posts, String viewer, boolean fullOriginals) {
        if (posts.isEmpty()) return List.of();
        List<String> ids = posts.stream().map(p -> p.id).toList();
        Set<String> originalIds = posts.stream().map(p -> p.repostOf).filter(x -> x != null)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<String, Post> originals = originalIds.isEmpty() ? Map.of()
                : mongo.find(Query.query(Criteria.where("_id").in(new ArrayList<>(originalIds))), Post.class).stream()
                        .collect(Collectors.toMap(p -> p.id, Function.identity()));
        Set<String> mediaIds = new LinkedHashSet<>();
        posts.forEach(p -> mediaIds.addAll(p.media));
        originals.values().forEach(p -> mediaIds.addAll(p.media));
        Map<String, String> types = mediaTypes(mediaIds);
        Set<String> authorIds = new LinkedHashSet<>();
        posts.forEach(p -> authorIds.add(p.authorId));
        originals.values().forEach(p -> authorIds.add(p.authorId));
        Map<String, String> avatars = avatars(authorIds);

        Map<String, Map<String, Long>> reactions = reactionCounts(ids);
        Map<String, Long> comments = countBy("comments", "postId", ids, null);
        Map<String, Long> reposts = countBy("posts", "repostOf", ids, new Document("kind", "REPOST"));
        Map<String, Long> quotes = countBy("posts", "repostOf", ids, new Document("kind", "QUOTE"));
        Map<String, String> mine = mongo.find(Query.query(Criteria.where("postId").in(ids).and("userId").is(viewer)), Like.class)
                .stream().collect(Collectors.toMap(l -> l.postId, l -> Reactions.of(l.type), (a, b) -> a));
        Set<String> saved = mongo.find(Query.query(Criteria.where("postId").in(ids).and("userId").is(viewer)), Bookmark.class)
                .stream().map(b -> b.postId).collect(Collectors.toSet());
        Set<String> shared = mongo.find(Query.query(Criteria.where("repostOf").in(ids).and("authorId").is(viewer).and("kind").is("REPOST")),
                Post.class).stream().map(p -> p.repostOf).collect(Collectors.toSet());

        List<Map<String, Object>> out = new ArrayList<>();
        for (Post p : posts) {
            Map<String, Object> m = body(p, types, avatars);
            Map<String, Long> rx = reactions.getOrDefault(p.id, Map.of());
            m.put("likes", rx.values().stream().mapToLong(Long::longValue).sum());
            m.put("reactions", rx);
            String my = mine.get(p.id);
            if (my != null) m.put("myReaction", my);
            m.put("liked", my != null);
            m.put("comments", comments.getOrDefault(p.id, 0L));
            m.put("reposts", reposts.getOrDefault(p.id, 0L));
            m.put("quotes", quotes.getOrDefault(p.id, 0L));
            m.put("repostedByMe", shared.contains(p.id));
            m.put("bookmarked", saved.contains(p.id));
            if (p.repostOf != null) {
                Post o = originals.get(p.repostOf);
                m.put("original", o == null ? Map.of("deleted", true) : body(o, types, avatars));
            }
            out.add(m);
        }
        if (fullOriginals) {
            List<Post> sharedPosts = posts.stream().filter(p -> "REPOST".equals(p.kind) && originals.containsKey(p.repostOf))
                    .map(p -> originals.get(p.repostOf)).distinct().toList();
            Map<String, Map<String, Object>> full = posts(sharedPosts, viewer, false).stream()
                    .collect(Collectors.toMap(v -> String.valueOf(v.get("id")), Function.identity()));
            for (Map<String, Object> m : out) {
                Object original = m.get("original");
                if (original instanceof Map<?, ?> o && full.containsKey(String.valueOf(o.get("id")))) {
                    m.put("original", full.get(String.valueOf(o.get("id"))));
                }
            }
        }
        return out;
    }

    /** What every copy of a post shows: who wrote it and what it says. */
    private Map<String, Object> body(Post p, Map<String, String> types, Map<String, String> avatars) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id);
        m.put("authorId", p.authorId);
        m.put("authorName", names.name(p.authorId));
        if (avatars.get(p.authorId) != null) m.put("authorAvatar", avatars.get(p.authorId));
        m.put("kind", p.kind == null ? "UPDATE" : p.kind);
        m.put("text", p.text == null ? "" : p.text);
        if (p.background != null) m.put("background", p.background);
        m.put("media", p.media);
        m.put("attachments", attachments(p.media, types));
        m.put("createdAt", p.createdAt);
        if (p.editedAt != null) m.put("editedAt", p.editedAt);
        return m;
    }

    private List<Map<String, Object>> attachments(List<String> ids, Map<String, String> types) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String id : ids) {
            String type = types.getOrDefault(id, "image/jpeg");
            String kind = PostRules.kindOf(type);
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("id", id);
            a.put("type", type);
            a.put("kind", kind == null ? "image" : kind);
            out.add(a);
        }
        return out;
    }

    public List<Map<String, Object>> comments(List<Comment> list, String viewer) {
        if (list.isEmpty()) return List.of();
        List<String> ids = list.stream().map(c -> c.id).toList();
        Map<String, Long> likes = countBy("comment_likes", "commentId", ids, null);
        Map<String, Long> replies = countBy("comments", "rootId", ids, null);
        Set<String> liked = mongo.find(Query.query(Criteria.where("commentId").in(ids).and("userId").is(viewer)), CommentLike.class)
                .stream().map(l -> l.commentId).collect(Collectors.toSet());
        Set<String> parentIds = list.stream().map(c -> c.parentId).filter(x -> x != null).collect(Collectors.toCollection(HashSet::new));
        Map<String, String> parentAuthor = parentIds.isEmpty() ? Map.of()
                : mongo.find(Query.query(Criteria.where("_id").in(new ArrayList<>(parentIds))), Comment.class).stream()
                        .collect(Collectors.toMap(c -> c.id, c -> c.authorId));
        Map<String, String> types = mediaTypes(list.stream().map(c -> c.media).filter(x -> x != null).toList());
        Map<String, String> avatars = avatars(list.stream().map(c -> c.authorId).collect(Collectors.toSet()));

        List<Map<String, Object>> out = new ArrayList<>();
        for (Comment c : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.id);
            m.put("postId", c.postId);
            m.put("authorId", c.authorId);
            m.put("authorName", names.name(c.authorId));
            if (avatars.get(c.authorId) != null) m.put("authorAvatar", avatars.get(c.authorId));
            m.put("text", c.text == null ? "" : c.text);
            m.put("createdAt", c.createdAt);
            if (c.editedAt != null) m.put("editedAt", c.editedAt);
            if (c.parentId != null) {
                m.put("parentId", c.parentId);
                m.put("rootId", c.rootId);
                String author = parentAuthor.get(c.parentId);
                if (author != null) m.put("replyToName", names.name(author));
            }
            m.put("media", c.media == null ? List.of() : List.of(c.media));
            m.put("attachments", c.media == null ? List.of() : attachments(List.of(c.media), types));
            m.put("likes", likes.getOrDefault(c.id, 0L));
            m.put("liked", liked.contains(c.id));
            m.put("replies", replies.getOrDefault(c.id, 0L));
            out.add(m);
        }
        return out;
    }

    /** How many documents in a collection point at each id through a field, for example comments per post. */
    private Map<String, Long> countBy(String collection, String field, Collection<String> ids, Document extra) {
        Map<String, Long> out = new HashMap<>();
        if (ids.isEmpty()) return out;
        Document match = new Document(field, new Document("$in", new ArrayList<>(ids)));
        if (extra != null) match.putAll(extra);
        List<Document> pipeline = List.of(new Document("$match", match),
                new Document("$group", new Document("_id", "$" + field).append("n", new Document("$sum", 1))));
        for (Document d : mongo.getCollection(collection).aggregate(pipeline)) {
            out.put(String.valueOf(d.get("_id")), ((Number) d.get("n")).longValue());
        }
        return out;
    }

    private Map<String, Map<String, Long>> reactionCounts(Collection<String> ids) {
        Map<String, Map<String, Long>> out = new HashMap<>();
        if (ids.isEmpty()) return out;
        List<Document> pipeline = List.of(
                new Document("$match", new Document("postId", new Document("$in", new ArrayList<>(ids)))),
                new Document("$group", new Document("_id", new Document("p", "$postId")
                        .append("t", new Document("$ifNull", List.of("$type", Reactions.DEFAULT))))
                        .append("n", new Document("$sum", 1))));
        for (Document d : mongo.getCollection("likes").aggregate(pipeline)) {
            Document key = d.get("_id", Document.class);
            out.computeIfAbsent(key.getString("p"), k -> new LinkedHashMap<>())
                    .merge(Reactions.of(key.getString("t")), ((Number) d.get("n")).longValue(), Long::sum);
        }
        return out;
    }
}
