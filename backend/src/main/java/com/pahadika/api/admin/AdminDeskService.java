package com.pahadika.api.admin;

import static com.pahadika.api.admin.AdminDeskDtos.*;

import com.pahadika.api.common.api.ApiException;
import java.net.URI;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminDeskService {
    private final JdbcTemplate jdbc;
    public AdminDeskService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<GalleryCategory> galleryCategories() {
        return jdbc.query("SELECT id,slug,name FROM community_categories WHERE active ORDER BY display_order,name",
                (rs, row) -> new GalleryCategory(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name")));
    }
    public List<GalleryItem> adminGallery() {
        return jdbc.query("""
                SELECT g.id,g.media_asset_id,g.category_id,c.name,g.caption,g.title,g.description,g.thumbnail_media_id,g.publication_state,g.active,m.content_type
                FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id
                JOIN media_assets m ON m.id=g.media_asset_id ORDER BY g.updated_at DESC,g.id
                """, (rs, row) -> galleryRow(rs));
    }
    public List<GalleryItem> publicGallery(UUID categoryId, String mediaType) {
        String type = clean(mediaType);
        return jdbc.query("""
                SELECT g.id,g.media_asset_id,g.category_id,c.name,g.caption,g.title,g.description,g.thumbnail_media_id,g.publication_state,g.active,m.content_type
                FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id
                JOIN media_assets m ON m.id=g.media_asset_id
                WHERE g.active AND g.publication_state='PUBLISHED' AND c.active AND m.publication_state='PUBLIC'
                  AND (CAST(? AS UUID) IS NULL OR g.category_id=?)
                  AND (CAST(? AS TEXT) IS NULL OR (?='PHOTO' AND m.content_type LIKE 'image/%') OR (?='VIDEO' AND m.content_type LIKE 'video/%'))
                ORDER BY g.created_at DESC,g.id
                """, (rs, row) -> galleryRow(rs), categoryId, categoryId, type, type, type);
    }
    public GalleryItem publicGalleryItem(UUID id) {
        return jdbc.query("""
                SELECT g.id,g.media_asset_id,g.category_id,c.name,g.caption,g.title,g.description,g.thumbnail_media_id,g.publication_state,g.active,m.content_type
                FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id JOIN media_assets m ON m.id=g.media_asset_id
                WHERE g.id=? AND g.active AND g.publication_state='PUBLISHED' AND c.active AND m.publication_state='PUBLIC'
                """, (rs, row) -> galleryRow(rs), id).stream().findFirst().orElseThrow(() -> missing("The video was not found."));
    }
    @Transactional
    public GalleryItem saveGallery(UUID id, GalleryWrite value, UUID actor) {
        if (!exists("SELECT EXISTS(SELECT 1 FROM community_categories WHERE id=? AND active)", value.categoryId())) bad("Choose an active category.");
        GalleryItem old = id == null ? null : requireGallery(id);
        assertMedia(value.mediaId(), actor, old == null ? null : old.mediaId(), null);
        String contentType = jdbc.queryForObject("SELECT content_type FROM media_assets WHERE id=?", String.class, value.mediaId());
        if (!contentType.startsWith("image/") && !contentType.startsWith("video/")) bad("Choose a photo or video file.");
        if (value.thumbnailMediaId() != null) {
            assertMedia(value.thumbnailMediaId(), actor, old == null ? null : old.thumbnailMediaId(), "image/");
        }
        String title = clean(value.title()) == null ? clean(value.caption()) : value.title().trim();
        if (title != null && title.length() > 220) title = title.substring(0, 220).trim();
        if (id == null) {
            id = jdbc.queryForObject("INSERT INTO admin_gallery_media(media_asset_id,category_id,caption,title,description,thumbnail_media_id,publication_state) VALUES (?,?,?,?,?,?,?) RETURNING id",
                    UUID.class, value.mediaId(), value.categoryId(), clean(value.caption()) == null ? "" : value.caption().trim(), title == null ? "" : title, clean(value.description()) == null ? "" : value.description().trim(), value.thumbnailMediaId(), value.publicationState());
        } else {
            jdbc.update("UPDATE admin_gallery_media SET media_asset_id=?,category_id=?,caption=?,title=?,description=?,thumbnail_media_id=?,publication_state=?,active=true,updated_at=now() WHERE id=?",
                    value.mediaId(), value.categoryId(), clean(value.caption()) == null ? "" : value.caption().trim(), title == null ? "" : title, clean(value.description()) == null ? "" : value.description().trim(), value.thumbnailMediaId(), value.publicationState(), id);
        }
        syncMedia(value.mediaId());
        if (old != null && !java.util.Objects.equals(old.mediaId(), value.mediaId())) syncMedia(old.mediaId());
        if (old != null && old.thumbnailMediaId() != null && !old.thumbnailMediaId().equals(value.thumbnailMediaId())) syncMedia(old.thumbnailMediaId());
        syncMedia(value.thumbnailMediaId());
        return requireGallery(id);
    }
    @Transactional
    public void deactivateGallery(UUID id) {
        GalleryItem old = requireGallery(id);
        jdbc.update("UPDATE admin_gallery_media SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id);
        syncMedia(old.mediaId());
    }

    public List<Festival> festivals(boolean publicOnly) {
        return jdbc.query("""
                SELECT f.id,f.slug,f.name,f.region,f.district_id,d.name AS district_name,f.festival_date,
                  f.date_notes,f.description,f.cover_media_id,f.publication_state,f.active
                FROM festivals f LEFT JOIN districts d ON d.id=f.district_id
                WHERE (?=false OR (f.active AND f.publication_state='PUBLISHED'))
                ORDER BY f.festival_date NULLS LAST,f.name
                """, (rs, row) -> new Festival(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"),
                        rs.getString("region"), rs.getObject("district_id", UUID.class), rs.getString("district_name"),
                        rs.getString("festival_date"), rs.getString("date_notes"), rs.getString("description"),
                        rs.getObject("cover_media_id", UUID.class), rs.getString("publication_state"), rs.getBoolean("active")), publicOnly);
    }
    public Festival festival(String slug, boolean publicOnly) {
        List<Festival> rows = jdbc.query("""
                SELECT f.id,f.slug,f.name,f.region,f.district_id,d.name AS district_name,f.festival_date,
                  f.date_notes,f.description,f.cover_media_id,f.publication_state,f.active
                FROM festivals f LEFT JOIN districts d ON d.id=f.district_id
                WHERE f.slug=? AND (?=false OR (f.active AND f.publication_state='PUBLISHED'))
                """, (rs, row) -> new Festival(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"),
                        rs.getString("region"), rs.getObject("district_id", UUID.class), rs.getString("district_name"),
                        rs.getString("festival_date"), rs.getString("date_notes"), rs.getString("description"),
                        rs.getObject("cover_media_id", UUID.class), rs.getString("publication_state"), rs.getBoolean("active")), slug, publicOnly);
        return rows.stream().findFirst().orElseThrow(() -> missing("The festival was not found."));
    }
    @Transactional
    public Festival saveFestival(UUID id, FestivalWrite value, UUID actor) {
        Festival old = id == null ? null : requireFestival(id);
        if (value.districtId() != null && !exists("SELECT EXISTS(SELECT 1 FROM districts WHERE id=? AND active)", value.districtId())) bad("Choose an active district.");
        LocalDate date = null;
        if (clean(value.festivalDate()) != null) {
            try { date = LocalDate.parse(value.festivalDate().trim()); } catch (RuntimeException exception) { bad("Enter a valid festival date."); }
        }
        assertMedia(value.coverMediaId(), actor, old == null ? null : old.coverMediaId(), "image/");
        String slug = old == null ? slug("festival", value.name()) : old.slug();
        if (id == null) {
            id = jdbc.queryForObject("""
                    INSERT INTO festivals(slug,name,region,district_id,festival_date,date_notes,description,cover_media_id,publication_state)
                    VALUES (?,?,?,?,?,?,?,?,?) RETURNING id
                    """, UUID.class, slug, value.name().trim(), blank(value.region()), value.districtId(), date,
                    blank(value.dateNotes()), value.description().trim(), value.coverMediaId(), value.publicationState());
        } else {
            jdbc.update("""
                    UPDATE festivals SET name=?,region=?,district_id=?,festival_date=?,date_notes=?,description=?,cover_media_id=?,
                    publication_state=?,active=true,updated_at=now() WHERE id=?
                    """, value.name().trim(), blank(value.region()), value.districtId(), date, blank(value.dateNotes()),
                    value.description().trim(), value.coverMediaId(), value.publicationState(), id);
        }
        syncMedia(value.coverMediaId());
        if (old != null && !java.util.Objects.equals(old.coverMediaId(), value.coverMediaId())) syncMedia(old.coverMediaId());
        return requireFestival(id);
    }
    @Transactional
    public void deactivateFestival(UUID id) {
        Festival old = requireFestival(id);
        jdbc.update("UPDATE festivals SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id);
        syncMedia(old.coverMediaId());
    }

    public List<NewsItem> news(boolean publicOnly) {
        return jdbc.query("""
                SELECT id,slug,title,summary,content,source_url,cover_media_id,pin_rank,publication_state,active
                FROM news_items WHERE (?=false OR (active AND publication_state='PUBLISHED'))
                ORDER BY pin_rank NULLS LAST,created_at DESC,id DESC
                """, (rs, row) -> newsRow(rs), publicOnly);
    }
    public NewsItem newsItem(String slug, boolean publicOnly) {
        List<NewsItem> rows = jdbc.query("""
                SELECT id,slug,title,summary,content,source_url,cover_media_id,pin_rank,publication_state,active
                FROM news_items WHERE slug=? AND (?=false OR (active AND publication_state='PUBLISHED'))
                """, (rs, row) -> newsRow(rs), slug, publicOnly);
        return rows.stream().findFirst().orElseThrow(() -> missing("The news item was not found."));
    }
    @Transactional
    public NewsItem saveNews(UUID id, NewsWrite value, UUID actor) {
        NewsItem old = id == null ? null : requireNews(id);
        validateUrl(value.sourceUrl());
        assertMedia(value.coverMediaId(), actor, old == null ? null : old.coverMediaId(), "image/");
        String slug = old == null ? slug("news", value.title()) : old.slug();
        lockNewsPins();
        Integer pinRank = null;
        if (value.pinned() && "PUBLISHED".equals(value.publicationState())) {
            pinRank = old != null && old.pinRank() != null ? old.pinRank() : nextNewsPinRank(id);
        }
        if (id == null) {
            id = jdbc.queryForObject("""
                    INSERT INTO news_items(slug,title,summary,content,source_url,cover_media_id,pin_rank,publication_state)
                    VALUES (?,?,?,?,?,?,?,?) RETURNING id
                    """, UUID.class, slug, value.title().trim(), blank(value.summary()), value.content().trim(),
                    clean(value.sourceUrl()), value.coverMediaId(), pinRank, value.publicationState());
        } else {
            jdbc.update("""
                    UPDATE news_items SET title=?,summary=?,content=?,source_url=?,cover_media_id=?,pin_rank=?,publication_state=?,active=true,updated_at=now()
                    WHERE id=?
                    """, value.title().trim(), blank(value.summary()), value.content().trim(), clean(value.sourceUrl()),
                    value.coverMediaId(), pinRank, value.publicationState(), id);
        }
        syncMedia(value.coverMediaId());
        if (old != null && !java.util.Objects.equals(old.coverMediaId(), value.coverMediaId())) syncMedia(old.coverMediaId());
        return requireNews(id);
    }
    @Transactional
    public void deactivateNews(UUID id) {
        NewsItem old = requireNews(id);
        lockNewsPins();
        jdbc.update("UPDATE news_items SET active=false,pin_rank=NULL,publication_state='DRAFT',updated_at=now() WHERE id=?", id);
        syncMedia(old.coverMediaId());
    }

    private void lockNewsPins() {
        jdbc.queryForObject("SELECT id FROM news_pin_guard WHERE id=1 FOR UPDATE", Integer.class);
    }

    private Integer nextNewsPinRank(UUID excludingId) {
        List<Integer> used = jdbc.queryForList("""
                SELECT pin_rank FROM news_items
                WHERE pin_rank IS NOT NULL AND (?::uuid IS NULL OR id<>?)
                """, Integer.class, excludingId, excludingId);
        for (int rank = 1; rank <= 3; rank++) if (!used.contains(rank)) return rank;
        throw new ApiException(HttpStatus.CONFLICT, "NEWS_PIN_LIMIT_REACHED", "Only three published news articles can be pinned at a time.");
    }

    public List<QuizCategory> quizCategories() {
        return jdbc.query("SELECT id,slug,name FROM quiz_categories WHERE active ORDER BY name",
                (rs, row) -> new QuizCategory(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name")));
    }
    public List<QuizQuestion> quizQuestions(boolean publicOnly) {
        List<UUID> ids = jdbc.query("SELECT id FROM quiz_questions WHERE (?=false OR (active AND publication_state='PUBLISHED')) ORDER BY created_at DESC,id DESC",
                (rs, row) -> rs.getObject(1, UUID.class), publicOnly);
        return ids.stream().map(this::requireQuestion).toList();
    }
    public List<PublicQuizQuestion> publicQuizQuestions(UUID categoryId, String difficulty) {
        return selectQuizQuestions(categoryId, normalizeDifficulty(difficulty), 10).stream()
                .map(question -> new PublicQuizQuestion(question.id(), question.categoryName(), question.difficulty(),
                        question.question(), question.options().stream()
                                .map(option -> new PublicQuizOption(option.id(), option.text())).toList()))
                .toList();
    }
    @Transactional
    public QuizSessionStart startQuiz(QuizStartRequest body, UUID userId) {
        if (body == null) bad("Choose quiz difficulty and category.");
        String difficulty = normalizeDifficulty(body.difficulty());
        UUID categoryId = body.categoryId();
        if (categoryId != null && !exists("SELECT EXISTS(SELECT 1 FROM quiz_categories WHERE id=? AND active)", categoryId)) {
            bad("Choose an active quiz category.");
        }
        List<SelectedQuestion> selected = selectQuizQuestions(categoryId, difficulty, 10);
        if (selected.isEmpty()) return new QuizSessionStart(null, 10, 0,
                "No published questions match those filters yet. Try another category or difficulty.", List.of());

        UUID sessionId = jdbc.queryForObject("""
                INSERT INTO quiz_sessions(user_id,category_id,difficulty,question_count,expires_at)
                VALUES (?,?,?,?,?) RETURNING id
                """, UUID.class, userId, categoryId, difficulty, selected.size(), OffsetDateTime.now(ZoneOffset.UTC).plusHours(2));
        List<PublicQuizQuestion> questions = new ArrayList<>();
        for (int index = 0; index < selected.size(); index++) {
            SelectedQuestion question = selected.get(index);
            String correctLabel = question.options().stream().filter(SelectedOption::correct)
                    .map(SelectedOption::text).findFirst().orElseThrow(() -> invalid("A quiz question is missing its correct answer."));
            UUID sessionQuestionId = jdbc.queryForObject("""
                    INSERT INTO quiz_session_questions(session_id,source_question_id,display_order,category_name,difficulty,
                      question_text,explanation,correct_option_label)
                    VALUES (?,?,?,?,?,?,?,?) RETURNING id
                    """, UUID.class, sessionId, question.id(), index, question.categoryName(), question.difficulty(),
                    question.question(), question.explanation(), correctLabel);
            List<PublicQuizOption> options = new ArrayList<>();
            int optionOrder = 0;
            for (SelectedOption option : question.options()) {
                UUID sessionOptionId = jdbc.queryForObject("""
                        INSERT INTO quiz_session_options(session_question_id,source_option_id,label,display_order,is_correct)
                        VALUES (?,?,?,?,?) RETURNING id
                        """, UUID.class, sessionQuestionId, option.id(), option.text(), optionOrder++, option.correct());
                options.add(new PublicQuizOption(sessionOptionId, option.text()));
            }
            questions.add(new PublicQuizQuestion(sessionQuestionId, question.categoryName(), question.difficulty(), question.question(), options));
        }
        String message = selected.size() < 10
                ? "Only " + selected.size() + " questions match those filters, so all available questions are included."
                : "Your 10-question quiz is ready.";
        return new QuizSessionStart(sessionId, 10, selected.size(), message, questions);
    }
    private List<SelectedQuestion> selectQuizQuestions(UUID categoryId, String difficulty, int limit) {
        List<SelectionRow> rows = jdbc.query("""
                WITH eligible AS (
                  SELECT q.id,q.question,q.explanation,c.name AS category_name,q.difficulty
                  FROM quiz_questions q JOIN quiz_categories c ON c.id=q.category_id
                  WHERE q.active AND q.publication_state='PUBLISHED' AND c.active
                    AND (CAST(? AS UUID) IS NULL OR q.category_id=?)
                    AND (?='MIX' OR q.difficulty=?)
                    AND (SELECT count(*) FROM quiz_options o WHERE o.question_id=q.id) BETWEEN 2 AND 8
                    AND (SELECT count(*) FROM quiz_options o WHERE o.question_id=q.id AND o.is_correct)=1
                ), picked AS (
                  SELECT eligible.*,row_number() OVER (ORDER BY random()) AS question_order
                  FROM (SELECT * FROM eligible ORDER BY random() LIMIT ?) eligible
                )
                SELECT p.id AS question_id,p.question,p.explanation,p.category_name,p.difficulty,
                  o.id AS option_id,o.label AS option_text,o.is_correct
                FROM picked p JOIN quiz_options o ON o.question_id=p.id
                ORDER BY p.question_order,o.display_order,o.id
                """, (rs, row) -> new SelectionRow(rs.getObject("question_id", UUID.class), rs.getString("question"),
                        rs.getString("explanation"), rs.getString("category_name"), rs.getString("difficulty"),
                        rs.getObject("option_id", UUID.class), rs.getString("option_text"), rs.getBoolean("is_correct")),
                categoryId, categoryId, difficulty, difficulty, limit);
        Map<UUID, SelectedQuestionBuilder> grouped = new LinkedHashMap<>();
        for (SelectionRow row : rows) {
            SelectedQuestionBuilder question = grouped.computeIfAbsent(row.questionId(), id ->
                    new SelectedQuestionBuilder(id, row.categoryName(), row.difficulty(), row.question(), row.explanation()));
            question.options.add(new SelectedOption(row.optionId(), row.optionText(), row.correct()));
        }
        return grouped.values().stream().map(SelectedQuestionBuilder::build).toList();
    }

    private static String normalizeDifficulty(String value) {
        String candidate = clean(value);
        if (candidate == null) return "MIX";
        candidate = candidate.toUpperCase(java.util.Locale.ROOT);
        if (!Set.of("EASY", "MEDIUM", "HARD", "MIX").contains(candidate)) bad("Choose Easy, Medium, Hard, or Mix difficulty.");
        return candidate;
    }

    @Transactional
    public List<QuizQuestion> saveQuizBatch(QuizBatchWrite batch) {
        List<QuizQuestion> saved = new ArrayList<>();
        for (QuizQuestionWrite question : batch.questions()) saved.add(saveQuizQuestion(null, question));
        return saved;
    }
    @Transactional
    public QuizQuestion saveQuizQuestion(UUID id, QuizQuestionWrite value) {
        if (!exists("SELECT EXISTS(SELECT 1 FROM quiz_categories WHERE id=? AND active)", value.categoryId())) bad("Choose an active quiz category.");
        if (value.options().stream().filter(QuizOptionWrite::correct).count() != 1) bad("Choose exactly one correct answer.");
        QuizQuestion old = id == null ? null : requireQuestion(id);
        if (id == null) {
            id = jdbc.queryForObject("""
                    INSERT INTO quiz_questions(category_id,difficulty,question,explanation,publication_state)
                    VALUES (?,?,?,?,?) RETURNING id
                    """, UUID.class, value.categoryId(), value.difficulty(), value.question().trim(), blank(value.explanation()), value.publicationState());
        } else {
            jdbc.update("""
                    UPDATE quiz_questions SET category_id=?,difficulty=?,question=?,explanation=?,publication_state=?,active=true,updated_at=now()
                    WHERE id=?
                    """, value.categoryId(), value.difficulty(), value.question().trim(), blank(value.explanation()), value.publicationState(), id);
            jdbc.update("DELETE FROM quiz_options WHERE question_id=?", id);
        }
        int order = 0;
        for (QuizOptionWrite option : value.options()) {
            jdbc.update("INSERT INTO quiz_options(question_id,label,display_order,is_correct) VALUES (?,?,?,?)",
                    id, option.text().trim(), order++, option.correct());
        }
        return requireQuestion(id);
    }
    @Transactional
    public void deactivateQuestion(UUID id) {
        requireQuestion(id);
        jdbc.update("UPDATE quiz_questions SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id);
    }
    @Transactional
    public QuizAttemptResult submitQuiz(QuizAttemptWrite body, UUID userId) {
        if (body == null) bad("The quiz session is missing.");
        SessionRow session = jdbc.query("""
                SELECT id,user_id,expires_at,submitted_at FROM quiz_sessions WHERE id=? FOR UPDATE
                """, (rs, row) -> new SessionRow(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                        rs.getObject("expires_at", OffsetDateTime.class), rs.getObject("submitted_at", OffsetDateTime.class)), body.sessionId())
                .stream().findFirst().orElseThrow(() -> missing("The quiz session was not found."));
        if (session.userId() != null && !session.userId().equals(userId)) throw missing("The quiz session was not found.");
        if (session.submittedAt() != null) throw new ApiException(HttpStatus.CONFLICT, "QUIZ_ALREADY_SUBMITTED", "This quiz has already been submitted.");
        if (session.expiresAt().isBefore(OffsetDateTime.now(ZoneOffset.UTC))) {
            throw new ApiException(HttpStatus.GONE, "QUIZ_SESSION_EXPIRED", "This quiz session has expired. Start another quiz.");
        }

        List<SessionQuestion> questions = sessionQuestions(session.id());
        if (questions.isEmpty()) throw missing("The quiz session has no questions.");
        Set<UUID> unique = new HashSet<>();
        Map<UUID, UUID> selectedIds = new java.util.HashMap<>();
        for (QuizAnswerWrite answer : body.answers() == null ? List.<QuizAnswerWrite>of() : body.answers()) {
            if (!unique.add(answer.questionId())) bad("A question was answered more than once.");
            selectedIds.put(answer.questionId(), answer.optionId());
        }
        Set<UUID> sessionQuestionIds = questions.stream().map(SessionQuestion::id).collect(java.util.stream.Collectors.toSet());
        if (!sessionQuestionIds.containsAll(selectedIds.keySet())) bad("Answers must belong to this quiz session.");

        List<AttemptWork> work = new ArrayList<>();
        for (SessionQuestion question : questions) {
            UUID selectedId = selectedIds.get(question.id());
            SessionOption selected = selectedId == null ? null : question.options().stream()
                    .filter(option -> option.id().equals(selectedId)).findFirst()
                    .orElseThrow(() -> invalid("Choose an answer from the options shown for this question."));
            work.add(new AttemptWork(question, selected, selected != null && selected.correct()));
        }
        int score = (int) work.stream().filter(AttemptWork::correct).count();
        int answered = (int) work.stream().filter(answer -> answer.selected() != null).count();
        int incorrect = answered - score;
        int unanswered = work.size() - answered;
        UUID attemptId = jdbc.queryForObject("INSERT INTO quiz_attempts(session_id,user_id,score,question_count) VALUES (?,?,?,?) RETURNING id",
                UUID.class, session.id(), session.userId(), score, work.size());
        List<QuizAnswerResult> results = new ArrayList<>();
        int order = 0;
        for (AttemptWork answer : work) {
            UUID snapshotId = jdbc.queryForObject("""
                    INSERT INTO quiz_attempt_questions(attempt_id,source_question_id,display_order,question_text,explanation,
                      correct_option_label,selected_option_label,is_correct)
                    VALUES (?,?,?,?,?,?,?,?) RETURNING id
                    """, UUID.class, attemptId, answer.question().sourceQuestionId(), order++, answer.question().question(),
                    answer.question().explanation(), answer.question().correctOptionLabel(),
                    answer.selected() == null ? null : answer.selected().text(), answer.correct());
            int optionOrder = 0;
            List<QuizResultOption> resultOptions = new ArrayList<>();
            for (SessionOption option : answer.question().options()) {
                boolean selected = answer.selected() != null && option.id().equals(answer.selected().id());
                jdbc.update("INSERT INTO quiz_attempt_options(attempt_question_id,display_order,label,was_correct,was_selected) VALUES (?,?,?,?,?)",
                        snapshotId, optionOrder++, option.text(), option.correct(), selected);
                resultOptions.add(new QuizResultOption(option.text(), option.correct(), selected));
            }
            results.add(new QuizAnswerResult(answer.question().id(), answer.question().question(),
                    answer.selected() == null ? null : answer.selected().text(), answer.question().correctOptionLabel(),
                    answer.selected() != null, answer.correct(), answer.question().explanation(), resultOptions));
        }
        jdbc.update("UPDATE quiz_sessions SET submitted_at=now() WHERE id=?", session.id());
        int percentage = Math.round(score * 100.0f / work.size());
        return new QuizAttemptResult(attemptId, score, work.size(), score, incorrect, unanswered, percentage,
                performanceMessage(percentage), results);
    }

    private List<SessionQuestion> sessionQuestions(UUID sessionId) {
        List<SessionQuestionRow> rows = jdbc.query("""
                SELECT q.id,q.source_question_id,q.display_order,q.question_text,q.explanation,q.correct_option_label,
                  o.id AS option_id,o.label AS option_text,o.display_order AS option_order,o.is_correct
                FROM quiz_session_questions q JOIN quiz_session_options o ON o.session_question_id=q.id
                WHERE q.session_id=? ORDER BY q.display_order,o.display_order
                """, (rs, row) -> new SessionQuestionRow(rs.getObject("id", UUID.class),
                        rs.getObject("source_question_id", UUID.class), rs.getInt("display_order"), rs.getString("question_text"),
                        rs.getString("explanation"), rs.getString("correct_option_label"), rs.getObject("option_id", UUID.class),
                        rs.getString("option_text"), rs.getInt("option_order"), rs.getBoolean("is_correct")), sessionId);
        Map<UUID, SessionQuestionBuilder> grouped = new LinkedHashMap<>();
        for (SessionQuestionRow row : rows) {
            SessionQuestionBuilder question = grouped.computeIfAbsent(row.id(), id -> new SessionQuestionBuilder(row));
            question.options.add(new SessionOption(row.optionId(), row.optionText(), row.correct(), row.optionOrder()));
        }
        return grouped.values().stream().map(SessionQuestionBuilder::build).toList();
    }

    private static String performanceMessage(int percentage) {
        if (percentage >= 90) return "Hurray! Excellent performance!";
        if (percentage >= 75) return "Excellent work! Keep it up.";
        if (percentage >= 60) return "Good job! You are improving.";
        if (percentage >= 40) return "Nice effort! More practice will help.";
        return "Keep learning. You can do better next time.";
    }

    private QuizQuestion requireQuestion(UUID id) {
        List<QuizQuestion> rows = jdbc.query("""
                SELECT q.id,q.category_id,c.name,q.difficulty,q.question,q.explanation,q.publication_state,q.active
                FROM quiz_questions q JOIN quiz_categories c ON c.id=q.category_id WHERE q.id=?
                """, (rs, row) -> new QuizQuestion(rs.getObject("id", UUID.class), rs.getObject("category_id", UUID.class),
                        rs.getString("name"), rs.getString("difficulty"), rs.getString("question"), rs.getString("explanation"),
                        rs.getString("publication_state"), rs.getBoolean("active"), options(rs.getObject("id", UUID.class))), id);
        if (rows.isEmpty()) throw missing("The quiz question was not found.");
        return rows.getFirst();
    }
    private PublicQuizQuestion publicQuestion(UUID id) {
        QuizQuestion full = requireQuestion(id);
        if (!full.active() || !"PUBLISHED".equals(full.publicationState()) || full.options().isEmpty()) throw missing("The quiz question was not found.");
        return new PublicQuizQuestion(full.id(), full.categoryName(), full.difficulty(), full.question(),
                full.options().stream().map(option -> new PublicQuizOption(option.id(), option.text())).toList());
    }
    private List<QuizOption> options(UUID questionId) {
        return jdbc.query("SELECT id,label,is_correct FROM quiz_options WHERE question_id=? ORDER BY display_order,id",
                (rs, row) -> new QuizOption(rs.getObject("id", UUID.class), rs.getString("label"), rs.getBoolean("is_correct")), questionId);
    }
    private GalleryItem requireGallery(UUID id) {
        return jdbc.query("""
                SELECT g.id,g.media_asset_id,g.category_id,c.name,g.caption,g.title,g.description,g.thumbnail_media_id,g.publication_state,g.active,m.content_type
                FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id JOIN media_assets m ON m.id=g.media_asset_id WHERE g.id=?
                """, (rs, row) -> galleryRow(rs), id).stream().findFirst().orElseThrow(() -> missing("The media item was not found."));
    }
    private Festival requireFestival(UUID id) {
        return festivals(false).stream().filter(item -> item.id().equals(id)).findFirst().orElseThrow(() -> missing("The festival was not found."));
    }
    private NewsItem requireNews(UUID id) {
        return news(false).stream().filter(item -> item.id().equals(id)).findFirst().orElseThrow(() -> missing("The news item was not found."));
    }
    private GalleryItem galleryRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        String contentType = rs.getString("content_type");
        UUID mediaId = rs.getObject("media_asset_id", UUID.class), thumbnail = rs.getObject("thumbnail_media_id", UUID.class);
        return new GalleryItem(rs.getObject("id", UUID.class), mediaId,
                "/media/" + rs.getObject("media_asset_id"), contentType.startsWith("video/") ? "VIDEO" : "PHOTO",
                rs.getObject("category_id", UUID.class), rs.getString("name"), rs.getString("caption"),
                rs.getString("title"), rs.getString("description"), thumbnail, thumbnail == null ? null : "/media/" + thumbnail,
                rs.getString("publication_state"), rs.getBoolean("active"));
    }
    private static NewsItem newsRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        Integer pinRank = rs.getObject("pin_rank", Integer.class);
        return new NewsItem(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("title"), rs.getString("summary"),
                rs.getString("content"), rs.getString("source_url"), rs.getObject("cover_media_id", UUID.class),
                pinRank != null, pinRank, rs.getString("publication_state"), rs.getBoolean("active"));
    }
    private void assertMedia(UUID id, UUID actor, UUID oldId, String requiredType) {
        if (id == null) return;
        List<String> rows = jdbc.query("SELECT content_type||':'||COALESCE(owner_id::text,'')||':'||media_kind||':'||publication_state FROM media_assets WHERE id=?",
                (rs, row) -> rs.getString(1), id);
        if (rows.isEmpty()) bad("Choose a media file that exists.");
        String[] parts = rows.getFirst().split(":", 4);
        if (requiredType != null && !parts[0].startsWith(requiredType)) bad("Choose an image file for the cover.");
        if (parts[2].startsWith("COMMUNITY_") || "PROFILE_IMAGE".equals(parts[2])) bad("Community submissions and profile photos cannot be reused as admin content media.");
        if (requiredType == null) {
            boolean approvedAdminPhoto = parts[0].startsWith("image/") && "CONTENT_PHOTO".equals(parts[2]);
            boolean approvedAdminVideo = parts[0].startsWith("video/") && "LOCATION_VIDEO".equals(parts[2]);
            if (!approvedAdminPhoto && !approvedAdminVideo) bad("Use a photo or video uploaded through the Admin Desk.");
        }
        if (!id.equals(oldId) && !actor.toString().equals(parts[1]) && !"PUBLIC".equals(parts[3])) bad("Choose a media file that you uploaded or that is already public.");
    }
    private void syncMedia(UUID id) {
        if (id == null) return;
        jdbc.update("""
                UPDATE media_assets m SET publication_state=CASE WHEN
                  EXISTS(SELECT 1 FROM admin_gallery_media g JOIN community_categories c ON c.id=g.category_id WHERE (g.media_asset_id=m.id OR g.thumbnail_media_id=m.id) AND g.active AND g.publication_state='PUBLISHED' AND c.active)
                  OR EXISTS(SELECT 1 FROM festivals f WHERE f.cover_media_id=m.id AND f.active AND f.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM news_items n WHERE n.cover_media_id=m.id AND n.active AND n.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM culture_topics t JOIN culture_categories c ON c.id=t.category_id WHERE t.cover_media_id=m.id AND t.active AND t.publication_state='PUBLISHED' AND c.active)
                  OR EXISTS(SELECT 1 FROM culture_comparisons x LEFT JOIN culture_categories c ON c.id=x.category_id WHERE (x.historical_media_id=m.id OR x.present_media_id=m.id) AND x.active AND x.publication_state='PUBLISHED' AND (c.id IS NULL OR c.active))
                  OR EXISTS(SELECT 1 FROM language_lessons l JOIN languages lang ON lang.id=l.language_id JOIN language_categories c ON c.id=l.category_id WHERE (l.audio_media_id=m.id OR l.cover_media_id=m.id) AND l.active AND l.publication_state='PUBLISHED' AND lang.active AND lang.publication_state='PUBLISHED' AND c.active AND c.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM stories s WHERE (s.cover_media_id=m.id OR s.audio_media_id=m.id) AND s.active AND s.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM homepage_hero_slides h WHERE h.media_asset_id=m.id AND h.active)
                  OR EXISTS(SELECT 1 FROM districts d WHERE d.cover_media_id=m.id AND d.active AND d.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM place_media pm JOIN tourist_places p ON p.id=pm.place_id JOIN districts d ON d.id=p.district_id WHERE pm.media_asset_id=m.id AND pm.active AND p.active AND p.publication_state='PUBLISHED' AND d.active AND d.publication_state='PUBLISHED')
                  OR EXISTS(SELECT 1 FROM community_submissions cs WHERE (cs.media_asset_id=m.id OR cs.cover_media_asset_id=m.id) AND cs.status='APPROVED' AND cs.is_published)
                THEN 'PUBLIC' ELSE 'PRIVATE' END WHERE m.id=? AND m.media_kind<>'PROFILE_IMAGE'
                """, id);
    }
    private boolean exists(String sql, UUID id) { return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, id)); }
    private static String slug(String prefix, String value) {
        String normalized = Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (normalized.isBlank()) normalized = prefix;
        return prefix + "-" + normalized.substring(0, Math.min(normalized.length(), 120)) + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String blank(String value) { return value == null ? "" : value.trim(); }
    private static void validateUrl(String value) {
        if (clean(value) == null) return;
        try { URI uri = URI.create(value.trim()); if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null) throw new IllegalArgumentException(); }
        catch (IllegalArgumentException exception) { bad("Enter a valid http or https source link."); }
    }
    private static void bad(String message) { throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ADMIN_CONTENT", message); }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ADMIN_CONTENT", message); }
    private static ApiException missing(String message) { return new ApiException(HttpStatus.NOT_FOUND, "ADMIN_CONTENT_NOT_FOUND", message); }
    private static <T> T require(T value, String message) { if (value == null) throw missing(message); return value; }
    private record SelectionRow(UUID questionId, String question, String explanation, String categoryName,
            String difficulty, UUID optionId, String optionText, boolean correct) { }
    private record SelectedOption(UUID id, String text, boolean correct) { }
    private record SelectedQuestion(UUID id, String categoryName, String difficulty, String question,
            String explanation, List<SelectedOption> options) { }
    private static final class SelectedQuestionBuilder {
        private final UUID id;
        private final String categoryName;
        private final String difficulty;
        private final String question;
        private final String explanation;
        private final List<SelectedOption> options = new ArrayList<>();
        private SelectedQuestionBuilder(UUID id, String categoryName, String difficulty, String question, String explanation) {
            this.id = id; this.categoryName = categoryName; this.difficulty = difficulty;
            this.question = question; this.explanation = explanation;
        }
        private SelectedQuestion build() { return new SelectedQuestion(id, categoryName, difficulty, question, explanation, List.copyOf(options)); }
    }
    private record SessionRow(UUID id, UUID userId, OffsetDateTime expiresAt, OffsetDateTime submittedAt) { }
    private record SessionQuestionRow(UUID id, UUID sourceQuestionId, int displayOrder, String question, String explanation,
            String correctOptionLabel, UUID optionId, String optionText, int optionOrder, boolean correct) { }
    private record SessionOption(UUID id, String text, boolean correct, int displayOrder) { }
    private record SessionQuestion(UUID id, UUID sourceQuestionId, int displayOrder, String question, String explanation,
            String correctOptionLabel, List<SessionOption> options) { }
    private static final class SessionQuestionBuilder {
        private final SessionQuestionRow row;
        private final List<SessionOption> options = new ArrayList<>();
        private SessionQuestionBuilder(SessionQuestionRow row) { this.row = row; }
        private SessionQuestion build() {
            return new SessionQuestion(row.id(), row.sourceQuestionId(), row.displayOrder(), row.question(), row.explanation(),
                    row.correctOptionLabel(), List.copyOf(options));
        }
    }
    private record AttemptWork(SessionQuestion question, SessionOption selected, boolean correct) { }
}
