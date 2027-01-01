package com.pahadika.api.engagement;

import static com.pahadika.api.engagement.Phase6Dtos.*;

import com.pahadika.api.common.api.ApiException;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Phase6Service {
    private final JdbcTemplate jdbc;
    private final ConcurrentHashMap<String, ArrayDeque<OffsetDateTime>> feedbackWindows = new ConcurrentHashMap<>();

    public Phase6Service(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<WishlistItem> wishlist(UUID userId) {
        return jdbc.query("""
            SELECT w.content_type,w.content_id,w.created_at saved_at,p.name title,p.summary,
              (SELECT '/api/v1/media/'||pm.media_asset_id FROM place_media pm WHERE pm.place_id=p.id AND pm.active ORDER BY pm.display_order LIMIT 1) image_url,
              NULL media_type,'/explore/places/'||p.slug href
            FROM user_wishlist_items w JOIN tourist_places p ON w.content_type='PLACE' AND p.id=w.content_id
              JOIN districts d ON d.id=p.district_id AND d.active AND d.publication_state='PUBLISHED'
            WHERE w.user_id=? AND p.active AND p.publication_state='PUBLISHED'
            UNION ALL
            SELECT w.content_type,w.content_id,w.created_at,s.title,s.introduction,
              CASE WHEN s.cover_media_id IS NULL THEN NULL ELSE '/api/v1/media/'||s.cover_media_id END,NULL,'/stories/'||s.slug
            FROM user_wishlist_items w JOIN stories s ON w.content_type='STORY' AND s.id=w.content_id
            WHERE w.user_id=? AND s.active AND s.publication_state='PUBLISHED'
            UNION ALL
            SELECT w.content_type,w.content_id,w.created_at,f.name,f.description,
              CASE WHEN f.cover_media_id IS NULL THEN NULL ELSE '/api/v1/media/'||f.cover_media_id END,NULL,'/lok-utsav/'||f.slug
            FROM user_wishlist_items w JOIN festivals f ON w.content_type='FESTIVAL' AND f.id=w.content_id
            WHERE w.user_id=? AND f.active AND f.publication_state='PUBLISHED'
            UNION ALL
            SELECT w.content_type,w.content_id,w.created_at,COALESCE(NULLIF(g.title,''),NULLIF(g.caption,''),'PahadiKa media'),g.description,
              '/api/v1/media/'||g.media_asset_id,m.content_type,
              CASE WHEN m.content_type LIKE 'video/%' THEN '/videos/'||g.id ELSE '/pahadi-rang/managed/'||g.id END
            FROM user_wishlist_items w JOIN admin_gallery_media g ON w.content_type='GALLERY' AND g.id=w.content_id
              JOIN community_categories cc ON cc.id=g.category_id AND cc.active
              JOIN media_assets m ON m.id=g.media_asset_id AND m.publication_state='PUBLIC'
            WHERE w.user_id=? AND g.active AND g.publication_state='PUBLISHED'
            UNION ALL
            SELECT w.content_type,w.content_id,w.created_at,s.title,s.description,
              CASE WHEN media.id IS NULL THEN NULL ELSE '/api/v1/media/'||media.id END,media.content_type,
              CASE WHEN s.contribution_type='STORY' THEN '/boli-sikho/stories/'||s.id ELSE '/pahadi-rang/'||s.id END
            FROM user_wishlist_items w JOIN community_submissions s ON w.content_type='COMMUNITY' AND s.id=w.content_id
              LEFT JOIN media_assets media ON media.id=COALESCE(s.cover_media_asset_id,s.media_asset_id) AND media.publication_state='PUBLIC'
            WHERE w.user_id=? AND s.status='APPROVED' AND s.is_published
            ORDER BY saved_at DESC
            """, (rs, row) -> new WishlistItem(rs.getString("content_type"), rs.getObject("content_id", UUID.class), rs.getString("title"), rs.getString("summary"), rs.getString("image_url"), rs.getString("media_type"), rs.getString("href"), rs.getObject("saved_at", OffsetDateTime.class)), userId, userId, userId, userId, userId);
    }

    public LikeStatus likeStatus(String contentType, UUID contentId, UUID userId) {
        String type = likeableType(contentType);
        requirePublishedContent(type, contentId);
        long count = jdbc.queryForObject("SELECT count(*) FROM content_likes WHERE content_type=? AND content_id=?", Long.class, type, contentId);
        boolean liked = userId != null && Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM content_likes WHERE user_id=? AND content_type=? AND content_id=?)",
                Boolean.class, userId, type, contentId));
        return new LikeStatus(count, liked);
    }

    @Transactional
    public LikeStatus setLike(UUID userId, String contentType, UUID contentId, boolean liked) {
        String type = likeableType(contentType);
        requirePublishedContent(type, contentId);
        if (liked) {
            jdbc.update("INSERT INTO content_likes(user_id,content_type,content_id) VALUES (?,?,?) ON CONFLICT DO NOTHING",
                    userId, type, contentId);
        } else {
            jdbc.update("DELETE FROM content_likes WHERE user_id=? AND content_type=? AND content_id=?",
                    userId, type, contentId);
        }
        return likeStatus(type, contentId, userId);
    }

    private void requirePublishedContent(String type, UUID id) {
        if (!targetExists(type, id)) throw new ApiException(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND", "That published item was not found.");
    }

    private static String likeableType(String value) {
        String type = value == null ? "" : value.toUpperCase(Locale.ROOT);
        if (!List.of("PLACE", "STORY", "FESTIVAL", "NEWS", "LESSON", "CULTURE", "GALLERY", "COMMUNITY").contains(type)) {
            throw invalid("Choose a supported published item to like.");
        }
        return type;
    }

    @Transactional
    public void saveWishlist(UUID userId, String type, UUID id) {
        String normalized = type.toUpperCase(Locale.ROOT);
        String existsQuery = switch (normalized) {
            case "PLACE" -> "SELECT EXISTS(SELECT 1 FROM tourist_places p JOIN districts d ON d.id=p.district_id WHERE p.id=? AND p.active AND p.publication_state='PUBLISHED' AND d.active AND d.publication_state='PUBLISHED')";
            case "STORY" -> "SELECT EXISTS(SELECT 1 FROM stories WHERE id=? AND active AND publication_state='PUBLISHED')";
            case "FESTIVAL" -> "SELECT EXISTS(SELECT 1 FROM festivals WHERE id=? AND active AND publication_state='PUBLISHED')";
            case "GALLERY" -> "SELECT EXISTS(SELECT 1 FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id JOIN media_assets m ON m.id=g.media_asset_id WHERE g.id=? AND g.active AND g.publication_state='PUBLISHED' AND c.active AND m.publication_state='PUBLIC')";
            case "COMMUNITY" -> "SELECT EXISTS(SELECT 1 FROM community_submissions WHERE id=? AND status='APPROVED' AND is_published)";
            default -> throw invalid("Choose a supported published item to save.");
        };
        if (!Boolean.TRUE.equals(jdbc.queryForObject(existsQuery, Boolean.class, id))) throw new ApiException(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND", "That published item was not found.");
        jdbc.update("INSERT INTO user_wishlist_items(user_id,content_type,content_id) VALUES (?,?,?) ON CONFLICT DO NOTHING", userId, normalized, id);
    }

    public void removeWishlist(UUID userId, String type, UUID id) {
        jdbc.update("DELETE FROM user_wishlist_items WHERE user_id=? AND content_type=? AND content_id=?", userId, type.toUpperCase(Locale.ROOT), id);
    }

    public List<SearchResult> search(String rawQuery) {
        String term = rawQuery == null ? "" : rawQuery.trim();
        if (term.length() < 2) throw invalid("Enter at least two characters to search.");
        if (term.length() > 120) term = term.substring(0, 120);
        String sql = """
            SELECT * FROM (
              SELECT 'PLACE' content_type,p.id,p.name title,p.summary summary,'/explore/places/'||p.slug href,
                (SELECT '/api/v1/media/'||pm.media_asset_id FROM place_media pm WHERE pm.place_id=p.id AND pm.active ORDER BY pm.display_order LIMIT 1) image_url
              FROM tourist_places p JOIN districts d ON d.id=p.district_id AND d.active AND d.publication_state='PUBLISHED'
              WHERE p.active AND p.publication_state='PUBLISHED' AND (position(lower(?) in lower(p.name||' '||p.summary||' '||p.description))>0)
              UNION ALL
              SELECT 'DISTRICT',d.id,d.name,d.introduction,'/explore/'||d.slug,CASE WHEN d.cover_media_id IS NULL THEN NULL ELSE '/api/v1/media/'||d.cover_media_id END
              FROM districts d WHERE d.active AND d.publication_state='PUBLISHED' AND position(lower(?) in lower(d.name||' '||d.introduction||' '||d.history))>0
              UNION ALL
              SELECT 'FESTIVAL',f.id,f.name,f.description,'/lok-utsav/'||f.slug,CASE WHEN f.cover_media_id IS NULL THEN NULL ELSE '/api/v1/media/'||f.cover_media_id END
              FROM festivals f WHERE f.active AND f.publication_state='PUBLISHED' AND position(lower(?) in lower(f.name||' '||f.region||' '||f.description))>0
              UNION ALL
              SELECT 'NEWS',n.id,n.title,n.summary,'/pahadi-samachar/'||n.slug,CASE WHEN n.cover_media_id IS NULL THEN NULL ELSE '/api/v1/media/'||n.cover_media_id END
              FROM news_items n WHERE n.active AND n.publication_state='PUBLISHED' AND position(lower(?) in lower(n.title||' '||n.summary||' '||n.content))>0
              UNION ALL
              SELECT 'STORY',s.id,s.title,s.introduction,'/stories/'||s.slug,CASE WHEN s.cover_media_id IS NULL THEN NULL ELSE '/api/v1/media/'||s.cover_media_id END
              FROM stories s WHERE s.active AND s.publication_state='PUBLISHED' AND position(lower(?) in lower(s.title||' '||s.introduction||' '||s.content))>0
              UNION ALL
              SELECT 'LESSON',x.id,x.title,concat_ws(' · ',l.name,c.name,x.roman_transliteration,x.english_translation),'/boli-sikho/'||l.slug||'/lessons/'||x.slug,CASE WHEN x.cover_media_id IS NULL THEN NULL ELSE '/api/v1/media/'||x.cover_media_id END
              FROM language_lessons x JOIN languages l ON l.id=x.language_id JOIN language_categories c ON c.id=x.category_id
              WHERE x.active AND x.publication_state='PUBLISHED' AND l.active AND l.publication_state='PUBLISHED' AND c.active AND c.publication_state='PUBLISHED'
                AND position(lower(?) in lower(x.title||' '||x.native_script||' '||x.roman_transliteration||' '||x.english_translation||' '||x.hindi_translation))>0
              UNION ALL
              SELECT 'CULTURE',t.id,t.title,t.introduction,'/sanskriti-gyan/topics/'||t.slug,CASE WHEN t.cover_media_id IS NULL THEN NULL ELSE '/api/v1/media/'||t.cover_media_id END
              FROM culture_topics t JOIN culture_categories c ON c.id=t.category_id AND c.active
              WHERE t.active AND t.publication_state='PUBLISHED' AND position(lower(?) in lower(t.title||' '||t.introduction||' '||t.body))>0
              UNION ALL
              SELECT 'GALLERY',g.id,COALESCE(NULLIF(g.title,''),g.caption),g.description,
                CASE WHEN m.content_type LIKE 'video/%' THEN '/videos/'||g.id ELSE '/pahadi-rang' END, '/api/v1/media/'||g.media_asset_id
              FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id AND c.active JOIN media_assets m ON m.id=g.media_asset_id
              WHERE g.active AND g.publication_state='PUBLISHED' AND c.active AND position(lower(?) in lower(g.title||' '||g.caption||' '||g.description))>0
              UNION ALL
              SELECT 'COMMUNITY',s.id,s.title,s.description,'/pahadi-rang/'||s.id,CASE WHEN s.media_asset_id IS NULL THEN NULL ELSE '/api/v1/media/'||s.media_asset_id END
              FROM community_submissions s WHERE s.status='APPROVED' AND s.is_published AND position(lower(?) in lower(s.title||' '||s.description))>0
            ) matches ORDER BY content_type,title LIMIT 90
            """;
        Object[] args = new Object[9]; java.util.Arrays.fill(args, term);
        return jdbc.query(sql, (rs, row) -> new SearchResult(rs.getString("content_type"), rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("summary"), rs.getString("href"), rs.getString("image_url")), args);
    }

    public QuizOverview quizOverview(UUID userId) {
        List<QuizAttempt> attempts = jdbc.query("""
            SELECT a.id,a.score,a.question_count,CASE WHEN a.question_count=0 THEN 0 ELSE round(a.score*100.0/a.question_count)::int END percentage,
              COALESCE(qc.name,'Mixed quiz') category,COALESCE(qs.difficulty,'MIX') difficulty,a.created_at
            FROM quiz_attempts a LEFT JOIN quiz_sessions qs ON qs.id=a.session_id LEFT JOIN quiz_categories qc ON qc.id=qs.category_id
            WHERE a.user_id=? ORDER BY a.created_at DESC,a.id DESC LIMIT 50
            """, (rs, row) -> new QuizAttempt(rs.getObject("id", UUID.class), rs.getInt("score"), rs.getInt("question_count"), rs.getInt("percentage"), rs.getString("category"), rs.getString("difficulty"), rs.getObject("created_at", OffsetDateTime.class)), userId);
        Long correct = jdbc.queryForObject("SELECT COALESCE(sum(score),0) FROM quiz_attempts WHERE user_id=?", Long.class, userId);
        Long total = jdbc.queryForObject("SELECT COALESCE(sum(question_count),0) FROM quiz_attempts WHERE user_id=?", Long.class, userId);
        Long count = jdbc.queryForObject("SELECT count(*) FROM quiz_attempts WHERE user_id=?", Long.class, userId);
        int accuracy = total == 0 ? 0 : (int) Math.round(correct * 100.0 / total);
        OffsetDateTime first = jdbc.query("SELECT min(created_at) FROM quiz_attempts WHERE user_id=?", rs -> { rs.next(); return rs.getObject(1, OffsetDateTime.class); }, userId);
        OffsetDateTime five = attemptTime(userId, 5); OffsetDateTime ten = attemptTime(userId, 10);
        OffsetDateTime high = jdbc.query("SELECT min(created_at) FROM quiz_attempts WHERE user_id=? AND question_count>0 AND score*100>=question_count*90", rs -> { rs.next(); return rs.getObject(1, OffsetDateTime.class); }, userId);
        List<Achievement> achievements = List.of(new Achievement("FIRST_QUIZ", "First step", "Complete your first quiz.", first != null, first),
                new Achievement("FIVE_QUIZZES", "Getting curious", "Complete five quizzes.", five != null, five),
                new Achievement("TEN_QUIZZES", "Quiz regular", "Complete ten quizzes.", ten != null, ten),
                new Achievement("HIGH_SCORE", "High score", "Score at least 90% on a quiz.", high != null, high));
        return new QuizOverview(count, correct, total, accuracy, attempts, achievements);
    }

    private OffsetDateTime attemptTime(UUID userId, int ordinal) {
        return jdbc.query("SELECT created_at FROM quiz_attempts WHERE user_id=? ORDER BY created_at,id OFFSET ? LIMIT 1", rs -> rs.next() ? rs.getObject(1, OffsetDateTime.class) : null, userId, ordinal - 1);
    }

    public List<LeaderboardRow> leaderboard() {
        return jdbc.query("""
            SELECT u.id,COALESCE(NULLIF(u.display_name,''),u.username) display_name,count(a.id) completed,
              CASE WHEN COALESCE(sum(a.question_count),0)=0 THEN 0 ELSE round(sum(a.score)*100.0/sum(a.question_count))::int END accuracy
            FROM users u JOIN quiz_attempts a ON a.user_id=u.id WHERE u.account_status='ACTIVE'
            GROUP BY u.id,u.display_name,u.username HAVING count(a.id)>0
            ORDER BY accuracy DESC,completed DESC,display_name LIMIT 25
            """, (rs, row) -> new LeaderboardRow(row + 1, rs.getObject("id", UUID.class), rs.getString("display_name"), rs.getLong("completed"), rs.getInt("accuracy")));
    }

    public ActivityOverview activity(UUID userId) {
        long saved = jdbc.queryForObject("SELECT count(*) FROM user_wishlist_items WHERE user_id=?", Long.class, userId);
        long quizzes = jdbc.queryForObject("SELECT count(*) FROM quiz_attempts WHERE user_id=?", Long.class, userId);
        long feedback = jdbc.queryForObject("SELECT count(*) FROM feedback_submissions WHERE user_id=?", Long.class, userId);
        long submissions = jdbc.queryForObject("SELECT count(*) FROM community_submissions WHERE contributor_user_id=?", Long.class, userId);
        return new ActivityOverview(saved, quizzes, feedback, submissions);
    }

    @Transactional
    public UUID submitFeedback(FeedbackWrite value, UUID userId, String remoteAddress) {
        allowFeedback(remoteAddress);
        String type = value.type().toUpperCase(Locale.ROOT);
        String targetType = value.targetType() == null ? null : value.targetType().toUpperCase(Locale.ROOT);
        if ("REPORT".equals(type)) {
            if (targetType == null || value.targetId() == null || !targetExists(targetType, value.targetId())) throw invalid("Choose an existing published item to report.");
        } else if (targetType != null || value.targetId() != null) throw invalid("Only reports can reference content.");
        String name = value.name() == null ? "" : value.name().trim();
        String email = value.email() == null ? "" : value.email().trim().toLowerCase(Locale.ROOT);
        String subject = value.subject().trim();
        String category = value.category().toUpperCase(Locale.ROOT);
        return jdbc.queryForObject("INSERT INTO feedback_submissions(user_id,submission_type,subject,category,sender_name,sender_email,target_type,target_id,message) VALUES (?,?,?,?,?,?,?,?,?) RETURNING id",
                UUID.class, userId, type, subject, category, name, email, targetType, value.targetId(), value.message().trim());
    }

    private boolean targetExists(String type, UUID id) {
        String query = switch (type) {
            case "PLACE" -> "SELECT EXISTS(SELECT 1 FROM tourist_places p JOIN districts d ON d.id=p.district_id WHERE p.id=? AND p.active AND p.publication_state='PUBLISHED' AND d.active AND d.publication_state='PUBLISHED')";
            case "STORY" -> "SELECT EXISTS(SELECT 1 FROM stories WHERE id=? AND active AND publication_state='PUBLISHED')";
            case "FESTIVAL" -> "SELECT EXISTS(SELECT 1 FROM festivals WHERE id=? AND active AND publication_state='PUBLISHED')";
            case "NEWS" -> "SELECT EXISTS(SELECT 1 FROM news_items WHERE id=? AND active AND publication_state='PUBLISHED')";
            case "LESSON" -> "SELECT EXISTS(SELECT 1 FROM language_lessons l JOIN languages lang ON lang.id=l.language_id JOIN language_categories lc ON lc.id=l.category_id WHERE l.id=? AND l.active AND l.publication_state='PUBLISHED' AND lang.active AND lang.publication_state='PUBLISHED' AND lc.active AND lc.publication_state='PUBLISHED')";
            case "CULTURE" -> "SELECT EXISTS(SELECT 1 FROM culture_topics t JOIN culture_categories cc ON cc.id=t.category_id WHERE t.id=? AND t.active AND t.publication_state='PUBLISHED' AND cc.active)";
            case "GALLERY" -> "SELECT EXISTS(SELECT 1 FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id AND c.active JOIN media_assets m ON m.id=g.media_asset_id AND m.publication_state='PUBLIC' WHERE g.id=? AND g.active AND g.publication_state='PUBLISHED')";
            case "COMMUNITY" -> "SELECT EXISTS(SELECT 1 FROM community_submissions s WHERE s.id=? AND s.status='APPROVED' AND s.is_published AND (s.category_id IS NULL OR EXISTS(SELECT 1 FROM community_categories c WHERE c.id=s.category_id AND c.active)) AND (s.district_id IS NULL OR EXISTS(SELECT 1 FROM districts d WHERE d.id=s.district_id AND d.active AND d.publication_state='PUBLISHED')) AND (s.media_asset_id IS NULL OR EXISTS(SELECT 1 FROM media_assets m WHERE m.id=s.media_asset_id AND m.publication_state='PUBLIC')) AND (s.cover_media_asset_id IS NULL OR EXISTS(SELECT 1 FROM media_assets m WHERE m.id=s.cover_media_asset_id AND m.publication_state='PUBLIC')))";
            default -> falseQuery();
        };
        return Boolean.TRUE.equals(jdbc.queryForObject(query, Boolean.class, id));
    }

    private static String falseQuery() { return "SELECT false"; }
    private synchronized void allowFeedback(String address) {
        String key = address == null || address.isBlank() ? "unknown" : address;
        OffsetDateTime now = OffsetDateTime.now();
        ArrayDeque<OffsetDateTime> entries = feedbackWindows.computeIfAbsent(key, unused -> new ArrayDeque<>());
        synchronized (entries) {
            while (!entries.isEmpty() && entries.getFirst().isBefore(now.minusHours(1))) entries.removeFirst();
            if (entries.size() >= 5) throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "FEEDBACK_RATE_LIMIT", "Please wait before sending another message.");
            entries.addLast(now);
        }
        if (feedbackWindows.size() > 5000) feedbackWindows.entrySet().removeIf(entry -> entry.getValue().isEmpty());
    }

    public List<FeedbackItem> feedbackQueue(String status) {
        String filter = status == null || status.isBlank() ? null : status.toUpperCase(Locale.ROOT);
        return jdbc.query("SELECT id,user_id,submission_type,subject,category,sender_name,sender_email,target_type,target_id,message,status,created_at,reviewed_at FROM feedback_submissions WHERE (?::text IS NULL OR status=?) ORDER BY CASE status WHEN 'NEW' THEN 0 WHEN 'REVIEWED' THEN 1 ELSE 2 END,created_at DESC LIMIT 300",
                (rs, row) -> new FeedbackItem(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class), rs.getString("submission_type"), rs.getString("subject"), rs.getString("category"), rs.getString("sender_name"), rs.getString("sender_email"), rs.getString("target_type"), rs.getObject("target_id", UUID.class), rs.getString("message"), rs.getString("status"), rs.getObject("created_at", OffsetDateTime.class), rs.getObject("reviewed_at", OffsetDateTime.class)), filter, filter);
    }

    public void updateFeedback(UUID id, String status, UUID reviewer) {
        int count = jdbc.update("UPDATE feedback_submissions SET status=?,reviewed_by=?,reviewed_at=CASE WHEN ?='NEW' THEN NULL ELSE now() END,updated_at=now() WHERE id=?", status, reviewer, status, id);
        if (count == 0) throw new ApiException(HttpStatus.NOT_FOUND, "FEEDBACK_NOT_FOUND", "The submission was not found.");
    }
    public void deleteFeedback(UUID id) { jdbc.update("DELETE FROM feedback_submissions WHERE id=?", id); }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message); }
}
