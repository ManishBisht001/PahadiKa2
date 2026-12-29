package com.pahadika.api.culture;

import static com.pahadika.api.culture.CultureDtos.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CultureRepository {
    private final JdbcTemplate jdbc;
    public CultureRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Category> cultureCategories(boolean admin) {
        return jdbc.query("SELECT id,slug,name,description,display_order,active FROM culture_categories WHERE (? OR active=true) ORDER BY display_order,name",
                (rs, row) -> new Category(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"), rs.getString("description"), rs.getInt("display_order"), rs.getBoolean("active")), admin);
    }

    public Category cultureCategory(UUID id) {
        return jdbc.query("SELECT id,slug,name,description,display_order,active FROM culture_categories WHERE id=?",
                (rs, row) -> new Category(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"), rs.getString("description"), rs.getInt("display_order"), rs.getBoolean("active")), id)
                .stream().findFirst().orElse(null);
    }

    public Category saveCultureCategory(UUID id, CategoryWrite value) {
        if (id == null) jdbc.update("INSERT INTO culture_categories(slug,name,description,display_order,active) VALUES (?,?,?,?,?)",
                value.slug(), value.name(), blank(value.description()), value.displayOrder(), value.active());
        else jdbc.update("UPDATE culture_categories SET slug=?,name=?,description=?,display_order=?,active=?,updated_at=now() WHERE id=?",
                value.slug(), value.name(), blank(value.description()), value.displayOrder(), value.active(), id);
        return id == null ? cultureCategoryBySlug(value.slug()) : cultureCategory(id);
    }

    private Category cultureCategoryBySlug(String slug) {
        return jdbc.query("SELECT id,slug,name,description,display_order,active FROM culture_categories WHERE slug=?",
                (rs, row) -> new Category(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"), rs.getString("description"), rs.getInt("display_order"), rs.getBoolean("active")), slug)
                .stream().findFirst().orElse(null);
    }

    public Page<Topic> topics(String search, String categorySlug, boolean featuredOnly, int page, int size, boolean admin) {
        String where = " WHERE (? OR (t.active=true AND t.publication_state='PUBLISHED' AND c.active=true)) AND (?::text IS NULL OR c.slug=?) AND (?=false OR t.featured=true) AND (?::text IS NULL OR lower(t.title) LIKE '%'||lower(?)||'%' OR lower(t.introduction) LIKE '%'||lower(?)||'%')";
        Object[] args = {admin, categorySlug, categorySlug, featuredOnly, search, search, search};
        long total = jdbc.queryForObject("SELECT count(*) FROM culture_topics t JOIN culture_categories c ON c.id=t.category_id" + where, Long.class, args);
        List<Topic> items = jdbc.query("SELECT t.id,t.category_id,c.slug category_slug,c.name category_name,t.slug,t.title,t.introduction,t.body,t.cover_media_id,t.cover_alt_text,t.source_name,t.source_url,t.content_status,t.publication_state,t.featured,t.display_order,t.active FROM culture_topics t JOIN culture_categories c ON c.id=t.category_id" + where + " ORDER BY t.featured DESC,t.display_order,t.title LIMIT ? OFFSET ?",
                (rs, row) -> topicRow(rs, admin), concat(args, size, page * size));
        return new Page<>(items, page, size, total, pages(total, size));
    }

    public Topic topicBySlug(String slug, boolean admin) {
        List<Topic> rows = jdbc.query("SELECT t.id,t.category_id,c.slug category_slug,c.name category_name,t.slug,t.title,t.introduction,t.body,t.cover_media_id,t.cover_alt_text,t.source_name,t.source_url,t.content_status,t.publication_state,t.featured,t.display_order,t.active FROM culture_topics t JOIN culture_categories c ON c.id=t.category_id WHERE t.slug=? AND (? OR (t.active=true AND t.publication_state='PUBLISHED'))",
                (rs, row) -> topicRow(rs, admin), slug, admin);
        return rows.stream().findFirst().orElse(null);
    }

    public Topic topic(UUID id) {
        List<Topic> rows = jdbc.query("SELECT t.id,t.category_id,c.slug category_slug,c.name category_name,t.slug,t.title,t.introduction,t.body,t.cover_media_id,t.cover_alt_text,t.source_name,t.source_url,t.content_status,t.publication_state,t.featured,t.display_order,t.active FROM culture_topics t JOIN culture_categories c ON c.id=t.category_id WHERE t.id=?",
                (rs, row) -> topicRow(rs, true), id);
        return rows.stream().findFirst().orElse(null);
    }

    private Topic topicRow(java.sql.ResultSet rs, boolean admin) throws java.sql.SQLException {
        UUID id = rs.getObject("id", UUID.class);
        UUID media = rs.getObject("cover_media_id", UUID.class);
        List<UUID> related = jdbc.query("SELECT r.related_topic_id FROM culture_topic_relationships r JOIN culture_topics t ON t.id=r.related_topic_id WHERE r.topic_id=? AND (? OR (t.active=true AND t.publication_state='PUBLISHED')) ORDER BY r.display_order", (r, i) -> r.getObject(1, UUID.class), id, admin);
        return new Topic(id, rs.getObject("category_id", UUID.class), rs.getString("category_slug"), rs.getString("category_name"),
                rs.getString("slug"), rs.getString("title"), rs.getString("introduction"), rs.getString("body"), media,
                media == null ? null : "/api/v1/media/" + media, rs.getString("cover_alt_text"), rs.getString("source_name"), rs.getString("source_url"),
                rs.getString("content_status"), rs.getString("publication_state"), rs.getBoolean("featured"), rs.getInt("display_order"), rs.getBoolean("active"),
                related);
    }

    public Topic saveTopic(UUID id, TopicWrite v) {
        Object[] fields = {v.categoryId(), v.slug(), v.title(), blank(v.introduction()), v.body(), v.coverMediaId(), blank(v.coverAltText()), blank(v.sourceName()), blank(v.sourceUrl()), v.contentStatus(), v.publicationState(), v.featured(), v.displayOrder(), v.active()};
        if (id == null) {
            jdbc.update("INSERT INTO culture_topics(category_id,slug,title,introduction,body,cover_media_id,cover_alt_text,source_name,source_url,content_status,publication_state,featured,display_order,active) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)", fields);
            id = jdbc.queryForObject("SELECT id FROM culture_topics WHERE slug=?", UUID.class, v.slug());
        } else jdbc.update("UPDATE culture_topics SET category_id=?,slug=?,title=?,introduction=?,body=?,cover_media_id=?,cover_alt_text=?,source_name=?,source_url=?,content_status=?,publication_state=?,featured=?,display_order=?,active=?,updated_at=now() WHERE id=?", append(fields, id));
        jdbc.update("DELETE FROM culture_topic_relationships WHERE topic_id=?", id);
        if (v.relatedTopicIds() != null) for (UUID related : v.relatedTopicIds()) if (!related.equals(id)) jdbc.update("INSERT INTO culture_topic_relationships(topic_id,related_topic_id,display_order) VALUES (?,?,?) ON CONFLICT DO NOTHING", id, related, v.relatedTopicIds().indexOf(related));
        return topic(id);
    }

    public void deactivateTopic(UUID id) { jdbc.update("UPDATE culture_topics SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id); }

    public Page<Comparison> comparisons(String search, boolean featuredOnly, int page, int size, boolean admin) {
        String where = " WHERE (? OR (x.active=true AND x.publication_state='PUBLISHED' AND (c.id IS NULL OR c.active=true))) AND (?=false OR x.featured=true) AND (?::text IS NULL OR lower(x.title) LIKE '%'||lower(?)||'%')";
        Object[] args = {admin, featuredOnly, search, search};
        long total = jdbc.queryForObject("SELECT count(*) FROM culture_comparisons x LEFT JOIN culture_categories c ON c.id=x.category_id" + where, Long.class, args);
        List<Comparison> items = jdbc.query("SELECT x.id,x.category_id,c.name category_name,x.slug,x.title,x.historical_label,x.present_label,x.historical_description,x.present_description,x.historical_media_id,x.present_media_id,x.evidence_note,x.editorial_note,x.source_name,x.source_url,x.content_status,x.publication_state,x.featured,x.display_order,x.active FROM culture_comparisons x LEFT JOIN culture_categories c ON c.id=x.category_id" + where + " ORDER BY x.featured DESC,x.display_order,x.title LIMIT ? OFFSET ?",
                (rs, row) -> comparisonRow(rs), concat(args, size, page * size));
        return new Page<>(items, page, size, total, pages(total, size));
    }

    public Comparison comparison(String slug, boolean admin) {
        List<Comparison> rows = jdbc.query("SELECT x.id,x.category_id,c.name category_name,x.slug,x.title,x.historical_label,x.present_label,x.historical_description,x.present_description,x.historical_media_id,x.present_media_id,x.evidence_note,x.editorial_note,x.source_name,x.source_url,x.content_status,x.publication_state,x.featured,x.display_order,x.active FROM culture_comparisons x LEFT JOIN culture_categories c ON c.id=x.category_id WHERE x.slug=? AND (? OR (x.active=true AND x.publication_state='PUBLISHED'))",
                (rs, row) -> comparisonRow(rs), slug, admin);
        return rows.stream().findFirst().orElse(null);
    }

    public Comparison comparison(UUID id) {
        List<Comparison> rows = jdbc.query("SELECT x.id,x.category_id,c.name category_name,x.slug,x.title,x.historical_label,x.present_label,x.historical_description,x.present_description,x.historical_media_id,x.present_media_id,x.evidence_note,x.editorial_note,x.source_name,x.source_url,x.content_status,x.publication_state,x.featured,x.display_order,x.active FROM culture_comparisons x LEFT JOIN culture_categories c ON c.id=x.category_id WHERE x.id=?",
                (rs, row) -> comparisonRow(rs), id);
        return rows.stream().findFirst().orElse(null);
    }

    private static Comparison comparisonRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        UUID historical = rs.getObject("historical_media_id", UUID.class), present = rs.getObject("present_media_id", UUID.class);
        return new Comparison(rs.getObject("id", UUID.class), rs.getObject("category_id", UUID.class), rs.getString("category_name"), rs.getString("slug"), rs.getString("title"),
                rs.getString("historical_label"), rs.getString("present_label"), rs.getString("historical_description"), rs.getString("present_description"),
                historical, historical == null ? null : "/api/v1/media/" + historical, present, present == null ? null : "/api/v1/media/" + present,
                rs.getString("evidence_note"), rs.getString("editorial_note"), rs.getString("source_name"), rs.getString("source_url"), rs.getString("content_status"), rs.getString("publication_state"), rs.getBoolean("featured"), rs.getInt("display_order"), rs.getBoolean("active"));
    }

    public Comparison saveComparison(UUID id, ComparisonWrite v) {
        Object[] fields = {v.categoryId(), v.slug(), v.title(), v.historicalLabel(), v.presentLabel(), v.historicalDescription(), v.presentDescription(), v.historicalMediaId(), v.presentMediaId(), blank(v.evidenceNote()), blank(v.editorialNote()), blank(v.sourceName()), blank(v.sourceUrl()), v.contentStatus(), v.publicationState(), v.featured(), v.displayOrder(), v.active()};
        if (id == null) {
            jdbc.update("INSERT INTO culture_comparisons(category_id,slug,title,historical_label,present_label,historical_description,present_description,historical_media_id,present_media_id,evidence_note,editorial_note,source_name,source_url,content_status,publication_state,featured,display_order,active) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", fields);
            id = jdbc.queryForObject("SELECT id FROM culture_comparisons WHERE slug=?", UUID.class, v.slug());
        } else jdbc.update("UPDATE culture_comparisons SET category_id=?,slug=?,title=?,historical_label=?,present_label=?,historical_description=?,present_description=?,historical_media_id=?,present_media_id=?,evidence_note=?,editorial_note=?,source_name=?,source_url=?,content_status=?,publication_state=?,featured=?,display_order=?,active=?,updated_at=now() WHERE id=?", append(fields, id));
        return comparison(id);
    }

    public void deactivateComparison(UUID id) { jdbc.update("UPDATE culture_comparisons SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id); }

    public List<Language> languages(boolean admin) {
        return jdbc.query("SELECT id,slug,name,context,writing_system_note,source_name,source_url,content_status,publication_state,display_order,active FROM languages WHERE (? OR (active=true AND publication_state='PUBLISHED')) ORDER BY display_order,name",
                (rs, row) -> languageRow(rs), admin);
    }

    public Language language(String slug, boolean admin) {
        return jdbc.query("SELECT id,slug,name,context,writing_system_note,source_name,source_url,content_status,publication_state,display_order,active FROM languages WHERE slug=? AND (? OR (active=true AND publication_state='PUBLISHED'))",
                (rs, row) -> languageRow(rs), slug, admin).stream().findFirst().orElse(null);
    }

    public Language language(UUID id) {
        return jdbc.query("SELECT id,slug,name,context,writing_system_note,source_name,source_url,content_status,publication_state,display_order,active FROM languages WHERE id=?",
                (rs, row) -> languageRow(rs), id).stream().findFirst().orElse(null);
    }

    private static Language languageRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Language(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"), rs.getString("context"), rs.getString("writing_system_note"), rs.getString("source_name"), rs.getString("source_url"), rs.getString("content_status"), rs.getString("publication_state"), rs.getInt("display_order"), rs.getBoolean("active"));
    }

    public Language saveLanguage(UUID id, LanguageWrite v) {
        Object[] fields = {v.slug(), v.name(), blank(v.context()), blank(v.writingSystemNote()), blank(v.sourceName()), blank(v.sourceUrl()), v.contentStatus(), v.publicationState(), v.displayOrder(), v.active()};
        if (id == null) {
            jdbc.update("INSERT INTO languages(slug,name,context,writing_system_note,source_name,source_url,content_status,publication_state,display_order,active) VALUES (?,?,?,?,?,?,?,?,?,?)", fields);
            id = jdbc.queryForObject("SELECT id FROM languages WHERE slug=?", UUID.class, v.slug());
        } else jdbc.update("UPDATE languages SET slug=?,name=?,context=?,writing_system_note=?,source_name=?,source_url=?,content_status=?,publication_state=?,display_order=?,active=?,updated_at=now() WHERE id=?", append(fields, id));
        return language(id);
    }

    public void deactivateLanguage(UUID id) { jdbc.update("UPDATE languages SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id); }

    public List<LanguageCategory> languageCategories(String languageSlug, boolean admin) {
        return jdbc.query("SELECT c.id,c.language_id,l.slug language_slug,c.slug,c.name,c.description,c.display_order,c.publication_state,c.active FROM language_categories c JOIN languages l ON l.id=c.language_id WHERE (?::text IS NULL OR l.slug=?) AND (? OR (l.active=true AND l.publication_state='PUBLISHED' AND c.active=true AND c.publication_state='PUBLISHED')) ORDER BY l.display_order,c.display_order,c.name",
                (rs, row) -> new LanguageCategory(rs.getObject("id", UUID.class), rs.getObject("language_id", UUID.class), rs.getString("language_slug"), rs.getString("slug"), rs.getString("name"), rs.getString("description"), rs.getInt("display_order"), rs.getString("publication_state"), rs.getBoolean("active")), languageSlug, languageSlug, admin);
    }

    public LanguageCategory languageCategory(UUID id) {
        return jdbc.query("SELECT c.id,c.language_id,l.slug language_slug,c.slug,c.name,c.description,c.display_order,c.publication_state,c.active FROM language_categories c JOIN languages l ON l.id=c.language_id WHERE c.id=?",
                (rs, row) -> new LanguageCategory(rs.getObject("id", UUID.class), rs.getObject("language_id", UUID.class), rs.getString("language_slug"), rs.getString("slug"), rs.getString("name"), rs.getString("description"), rs.getInt("display_order"), rs.getString("publication_state"), rs.getBoolean("active")), id).stream().findFirst().orElse(null);
    }

    public LanguageCategory saveLanguageCategory(UUID id, LanguageCategoryWrite v) {
        Object[] fields = {v.languageId(), v.slug(), v.name(), blank(v.description()), v.displayOrder(), v.publicationState(), v.active()};
        if (id == null) {
            jdbc.update("INSERT INTO language_categories(language_id,slug,name,description,display_order,publication_state,active) VALUES (?,?,?,?,?,?,?)", fields);
            id = jdbc.queryForObject("SELECT id FROM language_categories WHERE language_id=? AND slug=?", UUID.class, v.languageId(), v.slug());
        } else jdbc.update("UPDATE language_categories SET language_id=?,slug=?,name=?,description=?,display_order=?,publication_state=?,active=?,updated_at=now() WHERE id=?", append(fields, id));
        return languageCategory(id);
    }

    public void deactivateLanguageCategory(UUID id) { jdbc.update("UPDATE language_categories SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id); }

    public Page<Lesson> lessons(String languageSlug, String categorySlug, String difficulty, String search,
            boolean featuredOnly, int page, int size, boolean admin) {
        String where = " WHERE (? OR (l.active=true AND l.publication_state='PUBLISHED' AND c.active=true AND c.publication_state='PUBLISHED' AND x.active=true AND x.publication_state='PUBLISHED')) AND (?::text IS NULL OR l.slug=?) AND (?::text IS NULL OR c.slug=?) AND (?::text IS NULL OR x.difficulty=?) AND (?=false OR x.featured=true) AND (?::text IS NULL OR lower(x.title) LIKE '%'||lower(?)||'%')";
        Object[] args = {admin, languageSlug, languageSlug, categorySlug, categorySlug, difficulty, difficulty, featuredOnly, search, search};
        String from = " FROM language_lessons x JOIN languages l ON l.id=x.language_id JOIN language_categories c ON c.id=x.category_id";
        long total = jdbc.queryForObject("SELECT count(*)" + from + where, Long.class, args);
        List<Lesson> items = jdbc.query("SELECT x.id,x.language_id,l.slug language_slug,l.name language_name,x.category_id,c.slug category_slug,c.name category_name,x.slug,x.title,x.difficulty,x.description,x.native_script,x.roman_transliteration,x.hindi_translation,x.english_translation,x.audio_media_id,x.cover_media_id,x.content_status,x.source_name,x.source_url,x.publication_state,x.featured,x.sequence_order,x.active" + from + where + " ORDER BY x.featured DESC,x.sequence_order,x.title LIMIT ? OFFSET ?",
                (rs, row) -> lessonRow(rs), concat(args, size, page * size));
        return new Page<>(items, page, size, total, pages(total, size));
    }

    public Lesson lesson(String languageSlug, String lessonSlug, boolean admin) {
        List<Lesson> rows = jdbc.query("SELECT x.id,x.language_id,l.slug language_slug,l.name language_name,x.category_id,c.slug category_slug,c.name category_name,x.slug,x.title,x.difficulty,x.description,x.native_script,x.roman_transliteration,x.hindi_translation,x.english_translation,x.audio_media_id,x.cover_media_id,x.content_status,x.source_name,x.source_url,x.publication_state,x.featured,x.sequence_order,x.active FROM language_lessons x JOIN languages l ON l.id=x.language_id JOIN language_categories c ON c.id=x.category_id WHERE l.slug=? AND x.slug=? AND (? OR (l.active=true AND l.publication_state='PUBLISHED' AND c.active=true AND c.publication_state='PUBLISHED' AND x.active=true AND x.publication_state='PUBLISHED'))",
                (rs, row) -> lessonRow(rs), languageSlug, lessonSlug, admin);
        return rows.stream().findFirst().orElse(null);
    }

    public Lesson lesson(UUID id) {
        List<Lesson> rows = jdbc.query("SELECT x.id,x.language_id,l.slug language_slug,l.name language_name,x.category_id,c.slug category_slug,c.name category_name,x.slug,x.title,x.difficulty,x.description,x.native_script,x.roman_transliteration,x.hindi_translation,x.english_translation,x.audio_media_id,x.cover_media_id,x.content_status,x.source_name,x.source_url,x.publication_state,x.featured,x.sequence_order,x.active FROM language_lessons x JOIN languages l ON l.id=x.language_id JOIN language_categories c ON c.id=x.category_id WHERE x.id=?",
                (rs, row) -> lessonRow(rs), id);
        return rows.stream().findFirst().orElse(null);
    }

    public boolean lessonSlugInUse(UUID languageId, String slug, UUID excludingId) {
        Boolean exists = excludingId == null
                ? jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM language_lessons WHERE language_id=? AND slug=?)", Boolean.class, languageId, slug)
                : jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM language_lessons WHERE language_id=? AND slug=? AND id<>?)", Boolean.class, languageId, slug, excludingId);
        return Boolean.TRUE.equals(exists);
    }

    private Lesson lessonRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        UUID id = rs.getObject("id", UUID.class), audio = rs.getObject("audio_media_id", UUID.class), cover = rs.getObject("cover_media_id", UUID.class);
        List<Example> examples = jdbc.query("SELECT id,display_order,native_script,roman_transliteration,hindi_translation,english_translation,audio_media_id FROM language_lesson_examples WHERE lesson_id=? ORDER BY display_order,id",
                (r, i) -> { UUID exampleAudio = r.getObject("audio_media_id", UUID.class); return new Example(r.getObject("id", UUID.class), r.getInt("display_order"), r.getString("native_script"), r.getString("roman_transliteration"), r.getString("hindi_translation"), r.getString("english_translation"), exampleAudio, exampleAudio == null ? null : "/api/v1/media/" + exampleAudio); }, id);
        return new Lesson(id, rs.getObject("language_id", UUID.class), rs.getString("language_slug"), rs.getString("language_name"),
                rs.getObject("category_id", UUID.class), rs.getString("category_slug"), rs.getString("category_name"), rs.getString("slug"), rs.getString("title"),
                rs.getString("difficulty"), rs.getString("description"), rs.getString("native_script"), rs.getString("roman_transliteration"), rs.getString("hindi_translation"), rs.getString("english_translation"),
                audio, audio == null ? null : "/api/v1/media/" + audio, cover, cover == null ? null : "/api/v1/media/" + cover,
                rs.getString("content_status"), rs.getString("source_name"), rs.getString("source_url"), rs.getString("publication_state"), rs.getBoolean("featured"), rs.getInt("sequence_order"), rs.getBoolean("active"), examples);
    }

    public Lesson saveLesson(UUID id, LessonWrite v) {
        Object[] fields = {v.languageId(), v.categoryId(), v.slug(), v.title(), v.difficulty(), blank(v.description()), v.nativeScript(), v.romanTransliteration(), v.hindiTranslation(), v.englishTranslation(), v.audioMediaId(), v.coverMediaId(), v.contentStatus(), blank(v.sourceName()), blank(v.sourceUrl()), v.publicationState(), v.featured(), v.sequenceOrder(), v.active()};
        if (id == null) {
            jdbc.update("INSERT INTO language_lessons(language_id,category_id,slug,title,difficulty,description,native_script,roman_transliteration,hindi_translation,english_translation,audio_media_id,cover_media_id,content_status,source_name,source_url,publication_state,featured,sequence_order,active) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", fields);
            id = jdbc.queryForObject("SELECT id FROM language_lessons WHERE language_id=? AND slug=?", UUID.class, v.languageId(), v.slug());
        } else jdbc.update("UPDATE language_lessons SET language_id=?,category_id=?,slug=?,title=?,difficulty=?,description=?,native_script=?,roman_transliteration=?,hindi_translation=?,english_translation=?,audio_media_id=?,cover_media_id=?,content_status=?,source_name=?,source_url=?,publication_state=?,featured=?,sequence_order=?,active=?,updated_at=now() WHERE id=?", append(fields, id));
        jdbc.update("DELETE FROM language_lesson_examples WHERE lesson_id=?", id);
        if (v.examples() != null) for (int i = 0; i < v.examples().size(); i++) {
            ExampleWrite e = v.examples().get(i);
            jdbc.update("INSERT INTO language_lesson_examples(lesson_id,display_order,native_script,roman_transliteration,hindi_translation,english_translation,audio_media_id) VALUES (?,?,?,?,?,?,?)",
                    id, i, e.nativeScript(), e.romanTransliteration(), e.hindiTranslation(), e.englishTranslation(), e.audioMediaId());
        }
        return lesson(id);
    }

    public void deactivateLesson(UUID id) { jdbc.update("UPDATE language_lessons SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id); }

    public List<StoryCategory> storyCategories(boolean admin) {
        return jdbc.query("SELECT id,slug,name,description,display_order,active FROM story_categories WHERE (? OR active=true) ORDER BY display_order,name",
                (rs, row) -> new StoryCategory(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"), rs.getString("description"), rs.getInt("display_order"), rs.getBoolean("active")), admin);
    }

    public StoryCategory storyCategory(UUID id) {
        return jdbc.query("SELECT id,slug,name,description,display_order,active FROM story_categories WHERE id=?",
                (rs, row) -> new StoryCategory(rs.getObject("id", UUID.class), rs.getString("slug"), rs.getString("name"), rs.getString("description"), rs.getInt("display_order"), rs.getBoolean("active")), id).stream().findFirst().orElse(null);
    }

    public StoryCategory saveStoryCategory(UUID id, StoryCategoryWrite v) {
        if (id == null) {
            jdbc.update("INSERT INTO story_categories(slug,name,description,display_order,active) VALUES (?,?,?,?,?)", v.slug(), v.name(), blank(v.description()), v.displayOrder(), v.active());
            id = jdbc.queryForObject("SELECT id FROM story_categories WHERE slug=?", UUID.class, v.slug());
        } else jdbc.update("UPDATE story_categories SET slug=?,name=?,description=?,display_order=?,active=?,updated_at=now() WHERE id=?", v.slug(), v.name(), blank(v.description()), v.displayOrder(), v.active(), id);
        return storyCategory(id);
    }

    public void deactivateStoryCategory(UUID id) { jdbc.update("UPDATE story_categories SET active=false,updated_at=now() WHERE id=?", id); }

    public Page<Story> stories(String search, String categorySlug, String languageSlug, boolean featuredOnly,
            int page, int size, boolean admin) {
        String where = " WHERE (? OR (s.active=true AND s.publication_state='PUBLISHED')) AND (?::text IS NULL OR lower(s.title) LIKE '%'||lower(?)||'%' OR lower(s.introduction) LIKE '%'||lower(?)||'%') AND (?::text IS NULL OR EXISTS(SELECT 1 FROM story_category_relationships scr JOIN story_categories sc ON sc.id=scr.category_id WHERE scr.story_id=s.id AND sc.slug=? AND (? OR sc.active=true))) AND (?::text IS NULL OR EXISTS(SELECT 1 FROM languages l WHERE l.id=s.original_language_id AND l.slug=? AND (? OR (l.active=true AND l.publication_state='PUBLISHED')))) AND (?=false OR s.featured=true)";
        Object[] args = {admin, search, search, search, categorySlug, categorySlug, admin, languageSlug, languageSlug, admin, featuredOnly};
        long total = jdbc.queryForObject("SELECT count(*) FROM stories s" + where, Long.class, args);
        List<Story> items = jdbc.query("SELECT s.id,s.slug,s.title,s.introduction,s.content,s.original_language_id,l.name original_language_name,l.active original_language_active,l.publication_state original_language_state,s.original_language_label,s.original_language_content,s.hindi_translation,s.english_translation,s.story_type,s.attribution,s.source_name,s.source_url,s.cover_media_id,s.audio_media_id,s.cover_alt_text,s.content_status,s.publication_state,s.featured,s.display_order,s.active FROM stories s LEFT JOIN languages l ON l.id=s.original_language_id" + where + " ORDER BY s.featured DESC,s.display_order,s.title LIMIT ? OFFSET ?",
                (rs, row) -> storyRow(rs, admin), concat(args, size, page * size));
        return new Page<>(items, page, size, total, pages(total, size));
    }

    public Story story(String slug, boolean admin) {
        List<Story> rows = jdbc.query("SELECT s.id,s.slug,s.title,s.introduction,s.content,s.original_language_id,l.name original_language_name,l.active original_language_active,l.publication_state original_language_state,s.original_language_label,s.original_language_content,s.hindi_translation,s.english_translation,s.story_type,s.attribution,s.source_name,s.source_url,s.cover_media_id,s.audio_media_id,s.cover_alt_text,s.content_status,s.publication_state,s.featured,s.display_order,s.active FROM stories s LEFT JOIN languages l ON l.id=s.original_language_id WHERE s.slug=? AND (? OR (s.active=true AND s.publication_state='PUBLISHED'))",
                (rs, row) -> storyRow(rs, admin), slug, admin);
        return rows.stream().findFirst().orElse(null);
    }

    public Story story(UUID id) {
        List<Story> rows = jdbc.query("SELECT s.id,s.slug,s.title,s.introduction,s.content,s.original_language_id,l.name original_language_name,l.active original_language_active,l.publication_state original_language_state,s.original_language_label,s.original_language_content,s.hindi_translation,s.english_translation,s.story_type,s.attribution,s.source_name,s.source_url,s.cover_media_id,s.audio_media_id,s.cover_alt_text,s.content_status,s.publication_state,s.featured,s.display_order,s.active FROM stories s LEFT JOIN languages l ON l.id=s.original_language_id WHERE s.id=?",
                (rs, row) -> storyRow(rs, true), id);
        return rows.stream().findFirst().orElse(null);
    }

    private Story storyRow(java.sql.ResultSet rs, boolean admin) throws java.sql.SQLException {
        UUID id = rs.getObject("id", UUID.class), cover = rs.getObject("cover_media_id", UUID.class), audio = rs.getObject("audio_media_id", UUID.class);
        UUID languageId = rs.getObject("original_language_id", UUID.class);
        String languageName = rs.getString("original_language_name");
        if (!admin && languageId != null && (!rs.getBoolean("original_language_active") || !"PUBLISHED".equals(rs.getString("original_language_state")))) {
            languageId = null;
            languageName = null;
        }
        List<StoryCategory> categories = jdbc.query("SELECT c.id,c.slug,c.name,c.description,c.display_order,c.active FROM story_categories c JOIN story_category_relationships r ON r.category_id=c.id WHERE r.story_id=? AND (? OR c.active=true) ORDER BY c.display_order,c.name",
                (r, i) -> new StoryCategory(r.getObject("id", UUID.class), r.getString("slug"), r.getString("name"), r.getString("description"), r.getInt("display_order"), r.getBoolean("active")), id, admin);
        List<UUID> related = jdbc.query("SELECT r.related_story_id FROM story_relationships r JOIN stories s ON s.id=r.related_story_id WHERE r.story_id=? AND (? OR (s.active=true AND s.publication_state='PUBLISHED')) ORDER BY r.display_order", (r, i) -> r.getObject(1, UUID.class), id, admin);
        return new Story(id, rs.getString("slug"), rs.getString("title"), rs.getString("introduction"), rs.getString("content"),
                languageId, languageName, rs.getString("original_language_label"), rs.getString("original_language_content"), rs.getString("hindi_translation"), rs.getString("english_translation"),
                rs.getString("story_type"), rs.getString("attribution"), rs.getString("source_name"), rs.getString("source_url"), cover, cover == null ? null : "/api/v1/media/" + cover,
                audio, audio == null ? null : "/api/v1/media/" + audio, rs.getString("cover_alt_text"),
                rs.getString("content_status"), rs.getString("publication_state"), rs.getBoolean("featured"), rs.getInt("display_order"), rs.getBoolean("active"), categories, related);
    }

    public Story saveStory(UUID id, StoryWrite v) {
        Object[] fields = {v.slug(), v.title(), blank(v.introduction()), v.content(), v.originalLanguageId(), blank(v.originalLanguageLabel()), v.originalLanguageContent(), v.hindiTranslation(), v.englishTranslation(), v.storyType(), blank(v.attribution()), blank(v.sourceName()), blank(v.sourceUrl()), v.coverMediaId(), v.audioMediaId(), blank(v.coverAltText()), v.contentStatus(), v.publicationState(), v.featured(), v.displayOrder(), v.active()};
        if (id == null) {
            jdbc.update("INSERT INTO stories(slug,title,introduction,content,original_language_id,original_language_label,original_language_content,hindi_translation,english_translation,story_type,attribution,source_name,source_url,cover_media_id,audio_media_id,cover_alt_text,content_status,publication_state,featured,display_order,active) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", fields);
            id = jdbc.queryForObject("SELECT id FROM stories WHERE slug=?", UUID.class, v.slug());
        } else jdbc.update("UPDATE stories SET slug=?,title=?,introduction=?,content=?,original_language_id=?,original_language_label=?,original_language_content=?,hindi_translation=?,english_translation=?,story_type=?,attribution=?,source_name=?,source_url=?,cover_media_id=?,audio_media_id=?,cover_alt_text=?,content_status=?,publication_state=?,featured=?,display_order=?,active=?,updated_at=now() WHERE id=?", append(fields, id));
        jdbc.update("DELETE FROM story_category_relationships WHERE story_id=?", id);
        if (v.categoryIds() != null) for (UUID category : v.categoryIds()) jdbc.update("INSERT INTO story_category_relationships(story_id,category_id) VALUES (?,?) ON CONFLICT DO NOTHING", id, category);
        jdbc.update("DELETE FROM story_relationships WHERE story_id=?", id);
        if (v.relatedStoryIds() != null) for (int i = 0; i < v.relatedStoryIds().size(); i++) {
            UUID related = v.relatedStoryIds().get(i);
            if (!related.equals(id)) jdbc.update("INSERT INTO story_relationships(story_id,related_story_id,display_order) VALUES (?,?,?) ON CONFLICT DO NOTHING", id, related, i);
        }
        return story(id);
    }

    public void deactivateStory(UUID id) { jdbc.update("UPDATE stories SET active=false,publication_state='DRAFT',updated_at=now() WHERE id=?", id); }

    private static String blank(String value) { return value == null ? "" : value; }
    private static int pages(long total, int size) { return (int) ((total + size - 1) / size); }
    private static Object[] concat(Object[] values, Object... tail) { Object[] result = java.util.Arrays.copyOf(values, values.length + tail.length); System.arraycopy(tail, 0, result, values.length, tail.length); return result; }
    private static Object[] append(Object[] values, Object tail) { return concat(values, tail); }
}
