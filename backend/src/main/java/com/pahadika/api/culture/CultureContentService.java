package com.pahadika.api.culture;

import static com.pahadika.api.culture.CultureDtos.*;

import com.pahadika.api.common.api.ApiException;
import java.net.URI;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CultureContentService {
    private final CultureRepository repository;
    private final JdbcTemplate jdbc;

    public CultureContentService(CultureRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    public List<Category> cultureCategories(boolean admin) { return repository.cultureCategories(admin); }
    public Page<Topic> topics(String search, String category, boolean featured, int page, int size, boolean admin) {
        PageArgs args = page(page, size);
        return repository.topics(clean(search), clean(category), featured, args.page, args.size, admin);
    }
    public Topic topic(String slug, boolean admin) { return require(repository.topicBySlug(slug, admin), "CULTURE_TOPIC_NOT_FOUND", "The culture topic was not found."); }
    public Page<Comparison> comparisons(String search, boolean featured, int page, int size, boolean admin) {
        PageArgs args = page(page, size);
        return repository.comparisons(clean(search), featured, args.page, args.size, admin);
    }
    public Comparison comparison(String slug, boolean admin) { return require(repository.comparison(slug, admin), "CULTURE_COMPARISON_NOT_FOUND", "The comparison was not found."); }
    public List<Language> languages(boolean admin) { return repository.languages(admin); }
    public Language language(String slug, boolean admin) { return require(repository.language(slug, admin), "LANGUAGE_NOT_FOUND", "The language was not found."); }
    public List<LanguageCategory> languageCategories(String languageSlug, boolean admin) {
        if (languageSlug != null && !languageSlug.isBlank()) language(languageSlug, admin);
        return repository.languageCategories(languageSlug, admin);
    }
    public Page<Lesson> lessons(String language, String category, String difficulty, String search, boolean featured,
            int page, int size, boolean admin) {
        PageArgs args = page(page, size);
        if (clean(language) != null) this.language(language, admin);
        return repository.lessons(clean(language), clean(category), clean(difficulty), clean(search), featured, args.page, args.size, admin);
    }
    public Lesson lesson(String language, String slug, boolean admin) {
        this.language(language, admin);
        return require(repository.lesson(language, slug, admin), "LESSON_NOT_FOUND", "The lesson was not found.");
    }
    public List<StoryCategory> storyCategories(boolean admin) { return repository.storyCategories(admin); }
    public Page<Story> stories(String search, String category, String language, boolean featured, int page, int size, boolean admin) {
        PageArgs args = page(page, size);
        if (clean(language) != null) this.language(language, admin);
        return repository.stories(clean(search), clean(category), clean(language), featured, args.page, args.size, admin);
    }
    public Story story(String slug, boolean admin) { return require(repository.story(slug, admin), "STORY_NOT_FOUND", "The story was not found."); }

    @Transactional
    public Category saveCategory(UUID id, CategoryWrite value) {
        validateOrder(value.displayOrder());
        if (id != null) require(repository.cultureCategory(id), "CULTURE_CATEGORY_NOT_FOUND", "The culture category was not found.");
        Set<UUID> media = id == null ? new LinkedHashSet<>() : mediaForCultureCategory(id);
        Category saved = repository.saveCultureCategory(id, value);
        media.addAll(mediaForCultureCategory(saved.id()));
        refreshMedia(media);
        return saved;
    }

    @Transactional
    public void deactivateCategory(UUID id) {
        Category existing = require(repository.cultureCategory(id), "CULTURE_CATEGORY_NOT_FOUND", "The culture category was not found.");
        repository.saveCultureCategory(id, new CategoryWrite(existing.slug(), existing.name(), existing.description(), existing.displayOrder(), false));
        refreshMedia(mediaForCultureCategory(id));
    }

    @Transactional
    public Topic saveTopic(UUID id, TopicWrite value, UUID actor) {
        validateOrder(value.displayOrder());
        Category category = require(repository.cultureCategory(value.categoryId()), "CULTURE_CATEGORY_NOT_FOUND", "Choose an existing culture category.");
        if (id != null) require(repository.topic(id), "CULTURE_TOPIC_NOT_FOUND", "The culture topic was not found.");
        if ("PUBLISHED".equals(value.publicationState()) && !category.active()) throw invalid("Activate the culture category before publishing its topics.");
        validateUrl(value.sourceUrl());
        validateMedia(value.coverMediaId(), actor, "image/");
        List<UUID> related = unique(value.relatedTopicIds());
        for (UUID relatedId : related) if (relatedId.equals(id) || repository.topic(relatedId) == null) throw invalid("Choose existing, different related culture topics.");
        if ("PUBLISHED".equals(value.publicationState()) && "VERIFIED".equals(value.contentStatus()) && clean(value.sourceName()) == null && clean(value.sourceUrl()) == null) throw invalid("Verified culture content needs a source name or source URL.");
        Set<UUID> media = mediaIds(id == null ? null : repository.topic(id));
        Topic saved = repository.saveTopic(id, value);
        media.addAll(mediaIds(saved));
        refreshMedia(media);
        return saved;
    }

    @Transactional
    public Topic saveSimpleTopic(UUID id, SimpleTopicWrite value, UUID actor) {
        Topic old = id == null ? null : require(repository.topic(id), "CULTURE_TOPIC_NOT_FOUND", "The culture topic was not found.");
        String title = value.title().trim();
        String slug = old == null ? generatedContentSlug(title, "topic") : old.slug();
        String state = value.publicationState() == null ? (old == null ? "DRAFT" : old.publicationState()) : value.publicationState();
        TopicWrite expanded = new TopicWrite(value.categoryId(), slug, title,
                old == null ? "" : old.introduction(), value.content().trim(), value.coverMediaId(),
                value.coverMediaId() == null ? null : title,
                old == null ? null : old.sourceName(), old == null ? null : old.sourceUrl(),
                old == null ? "UNVERIFIED" : old.contentStatus(), state,
                old != null && old.featured(), old == null ? 0 : old.displayOrder(), true,
                old == null ? List.of() : old.relatedTopicIds());
        return saveTopic(id, expanded, actor);
    }

    @Transactional
    public void deactivateTopic(UUID id) {
        Topic old = require(repository.topic(id), "CULTURE_TOPIC_NOT_FOUND", "The culture topic was not found.");
        repository.deactivateTopic(id);
        refreshMedia(mediaIds(old));
    }

    @Transactional
    public Comparison saveComparison(UUID id, ComparisonWrite value, UUID actor) {
        validateOrder(value.displayOrder());
        if (id != null) require(repository.comparison(id), "CULTURE_COMPARISON_NOT_FOUND", "The comparison was not found.");
        Category category = value.categoryId() == null ? null : require(repository.cultureCategory(value.categoryId()), "CULTURE_CATEGORY_NOT_FOUND", "Choose an existing culture category.");
        if ("PUBLISHED".equals(value.publicationState()) && category != null && !category.active()) throw invalid("Activate the culture category before publishing its comparison.");
        validateUrl(value.sourceUrl());
        validateMedia(value.historicalMediaId(), actor, "image/");
        validateMedia(value.presentMediaId(), actor, "image/");
        if ("PUBLISHED".equals(value.publicationState()) && clean(value.evidenceNote()) == null && clean(value.sourceUrl()) == null && clean(value.sourceName()) == null) throw invalid("Published comparisons need a source or a documented evidence note.");
        Set<UUID> media = mediaIds(id == null ? null : repository.comparison(id));
        Comparison saved = repository.saveComparison(id, value);
        media.addAll(mediaIds(saved));
        refreshMedia(media);
        return saved;
    }

    @Transactional
    public void deactivateComparison(UUID id) {
        Comparison old = require(repository.comparison(id), "CULTURE_COMPARISON_NOT_FOUND", "The comparison was not found.");
        repository.deactivateComparison(id);
        refreshMedia(mediaIds(old));
    }

    @Transactional
    public Language saveLanguage(UUID id, LanguageWrite value) {
        validateOrder(value.displayOrder());
        validateUrl(value.sourceUrl());
        if (id != null) require(repository.language(id), "LANGUAGE_NOT_FOUND", "The language was not found.");
        Set<UUID> media = id == null ? new LinkedHashSet<>() : mediaForLanguage(id);
        Language saved = repository.saveLanguage(id, value);
        media.addAll(mediaForLanguage(saved.id()));
        refreshMedia(media);
        return saved;
    }
    @Transactional
    public void deactivateLanguage(UUID id) {
        require(repository.language(id), "LANGUAGE_NOT_FOUND", "The language was not found.");
        Set<UUID> media = mediaForLanguage(id);
        repository.deactivateLanguage(id);
        refreshMedia(media);
    }

    @Transactional
    public LanguageCategory saveLanguageCategory(UUID id, LanguageCategoryWrite value) {
        validateOrder(value.displayOrder());
        Language language = require(repository.language(value.languageId()), "LANGUAGE_NOT_FOUND", "Choose an existing language.");
        if ("PUBLISHED".equals(value.publicationState()) && !language.active()) throw invalid("Activate the language before publishing lesson categories.");
        if (id != null) require(repository.languageCategory(id), "LANGUAGE_CATEGORY_NOT_FOUND", "The lesson category was not found.");
        Set<UUID> media = id == null ? new LinkedHashSet<>() : mediaForLanguageCategory(id);
        LanguageCategory saved = repository.saveLanguageCategory(id, value);
        media.addAll(mediaForLanguageCategory(saved.id()));
        refreshMedia(media);
        return saved;
    }
    @Transactional
    public void deactivateLanguageCategory(UUID id) {
        require(repository.languageCategory(id), "LANGUAGE_CATEGORY_NOT_FOUND", "The lesson category was not found.");
        Set<UUID> media = mediaForLanguageCategory(id);
        repository.deactivateLanguageCategory(id);
        refreshMedia(media);
    }

    @Transactional
    public Lesson saveLesson(UUID id, SimpleLessonWrite value, UUID actor) {
        LanguageCategory category = require(repository.languageCategory(value.categoryId()), "LANGUAGE_CATEGORY_NOT_FOUND", "Choose an existing lesson category.");
        Language language = require(repository.language(category.languageId()), "LANGUAGE_NOT_FOUND", "Choose an existing language.");
        Lesson existing = id == null ? null : require(repository.lesson(id), "LESSON_NOT_FOUND", "The lesson was not found.");
        String slug = generatedLessonSlug(category, value.sentence(), language.id(), id);
        String title = value.sentence().trim();
        if (title.length() > 180) title = title.substring(0, 180).trim();
        String state = value.publicationState() == null ? (existing == null ? "DRAFT" : existing.publicationState()) : value.publicationState();
        LessonWrite expanded = new LessonWrite(language.id(), category.id(), slug, title, "BEGINNER", "",
                value.sentence().trim(), null, value.hindiMeaning().trim(), clean(value.englishMeaning()),
                value.audioMediaId(), existing == null ? null : existing.coverMediaId(),
                existing == null ? "UNVERIFIED" : existing.contentStatus(),
                existing == null ? null : existing.sourceName(), existing == null ? null : existing.sourceUrl(),
                state, existing != null && existing.featured(), existing == null ? 0 : existing.sequenceOrder(),
                existing == null || existing.active(), value.examples() == null
                        ? existing == null ? List.of() : existing.examples().stream().map(example -> new ExampleWrite(example.nativeScript(), example.romanTransliteration(), example.hindiTranslation(), example.englishTranslation(), example.audioMediaId())).toList()
                        : value.examples());
        return saveLesson(id, expanded, actor);
    }

    @Transactional
    public Lesson saveLesson(UUID id, LessonWrite value, UUID actor) {
        validateOrder(value.sequenceOrder());
        Language language = require(repository.language(value.languageId()), "LANGUAGE_NOT_FOUND", "Choose an existing language.");
        LanguageCategory category = require(repository.languageCategory(value.categoryId()), "LANGUAGE_CATEGORY_NOT_FOUND", "Choose an existing lesson category.");
        if (id != null) require(repository.lesson(id), "LESSON_NOT_FOUND", "The lesson was not found.");
        if (!language.id().equals(category.languageId())) throw invalid("The lesson category must belong to the selected language.");
        if ("PUBLISHED".equals(value.publicationState()) && (!language.active() || !"PUBLISHED".equals(language.publicationState()) || !category.active() || !"PUBLISHED".equals(category.publicationState()))) throw invalid("Activate and publish the language and lesson category first.");
        validateUrl(value.sourceUrl());
        validateMedia(value.coverMediaId(), actor, "image/");
        validateMedia(value.audioMediaId(), actor, "audio/");
        if (value.examples() != null) for (ExampleWrite example : value.examples()) {
            if (example == null) throw invalid("Lesson examples cannot be empty rows.");
            validateMedia(example.audioMediaId(), actor, "audio/");
        }
        Set<UUID> media = mediaIds(id == null ? null : repository.lesson(id));
        Lesson saved = repository.saveLesson(id, value);
        media.addAll(mediaIds(saved));
        refreshMedia(media);
        return saved;
    }

    private String generatedLessonSlug(LanguageCategory category, String sentence, UUID languageId, UUID lessonId) {
        String normalized = Normalizer.normalize(sentence.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (normalized.isBlank()) normalized = "sentence";
        String prefix = category.slug() + "-";
        normalized = normalized.substring(0, Math.min(normalized.length(), 95 - prefix.length()));
        String base = prefix + normalized;
        String candidate = base;
        for (int suffix = 2; repository.lessonSlugInUse(languageId, candidate, lessonId); suffix++) {
            String tail = "-" + suffix;
            candidate = base.substring(0, Math.min(base.length(), 120 - tail.length())) + tail;
        }
        return candidate;
    }
    @Transactional
    public void deactivateLesson(UUID id) {
        Lesson old = require(repository.lesson(id), "LESSON_NOT_FOUND", "The lesson was not found.");
        repository.deactivateLesson(id);
        refreshMedia(mediaIds(old));
    }

    @Transactional
    public StoryCategory saveStoryCategory(UUID id, StoryCategoryWrite value) {
        validateOrder(value.displayOrder());
        if (id != null) require(repository.storyCategory(id), "STORY_CATEGORY_NOT_FOUND", "The story category was not found.");
        return repository.saveStoryCategory(id, value);
    }
    @Transactional
    public void deactivateStoryCategory(UUID id) {
        require(repository.storyCategory(id), "STORY_CATEGORY_NOT_FOUND", "The story category was not found.");
        repository.deactivateStoryCategory(id);
    }

    @Transactional
    public Story saveStory(UUID id, StoryWrite value, UUID actor) {
        validateOrder(value.displayOrder());
        Story existing = id == null ? null : require(repository.story(id), "STORY_NOT_FOUND", "The story was not found.");
        validateUrl(value.sourceUrl());
        Language originalLanguage = value.originalLanguageId() == null ? null : require(repository.language(value.originalLanguageId()), "LANGUAGE_NOT_FOUND", "Choose an existing language.");
        validateMedia(value.coverMediaId(), actor, "image/", existing != null && value.coverMediaId() != null && value.coverMediaId().equals(existing.coverMediaId()));
        validateMedia(value.audioMediaId(), actor, "audio/", existing != null && value.audioMediaId() != null && value.audioMediaId().equals(existing.audioMediaId()));
        List<UUID> categoryIds = unique(value.categoryIds());
        if (categoryIds.isEmpty() && "PUBLISHED".equals(value.publicationState())) throw invalid("Choose at least one category before publishing a story.");
        List<StoryCategory> availableCategories = repository.storyCategories(true);
        Set<UUID> allowedCategories = availableCategories.stream().map(StoryCategory::id).collect(java.util.stream.Collectors.toSet());
        if (!allowedCategories.containsAll(categoryIds)) throw invalid("Choose existing story categories.");
        if ("PUBLISHED".equals(value.publicationState()) && availableCategories.stream().filter(category -> categoryIds.contains(category.id())).anyMatch(category -> !category.active())) throw invalid("Activate story categories before publishing a story in them.");
        List<UUID> related = unique(value.relatedStoryIds());
        for (UUID relatedId : related) if (relatedId.equals(id) || repository.story(relatedId) == null) throw invalid("Choose existing, different related stories.");
        if ("PUBLISHED".equals(value.publicationState())) {
            if (originalLanguage != null && (!originalLanguage.active() || !"PUBLISHED".equals(originalLanguage.publicationState()))) throw invalid("Publish the story language before attaching it to public content.");
            if (!"COMMUNITY_SUBMITTED".equals(value.storyType()) && !"ADMIN_CREATED".equals(value.storyType()) && clean(value.attribution()) == null) throw invalid("Published editorial stories need author or source attribution.");
            if ("DOCUMENTED_TRADITION".equals(value.storyType()) && (clean(value.sourceName()) == null && clean(value.sourceUrl()) == null || !"VERIFIED".equals(value.contentStatus()))) throw invalid("A documented traditional story needs a named source and verified status.");
            if ("ADAPTED".equals(value.storyType()) && clean(value.sourceName()) == null && clean(value.sourceUrl()) == null) throw invalid("Adapted stories need their source identified.");
        }
        Set<UUID> media = mediaIds(id == null ? null : repository.story(id));
        Story saved = repository.saveStory(id, value);
        media.addAll(mediaIds(saved));
        refreshMedia(media);
        return saved;
    }

    @Transactional
    public Story saveSimpleStory(UUID id, SimpleStoryWrite value, UUID actor) {
        Story old = id == null ? null : require(repository.story(id), "STORY_NOT_FOUND", "The story was not found.");
        Language language = require(repository.language(value.languageId()), "LANGUAGE_NOT_FOUND", "Choose an existing language.");
        String storyText = clean(value.storyText());
        UUID audioId = value.audioMediaId();
        UUID coverId = value.coverMediaId();
        if (storyText == null && audioId == null) throw invalid("Add story text or upload an audio file.");
        String title = storyText == null ? "Audio story · " + language.name() : storyText.lines().findFirst().orElse("Story").trim();
        if (title.length() > 220) title = title.substring(0, 220).trim();
        if (title.isBlank()) title = "Audio story · " + language.name();
        StoryCategory category = repository.storyCategories(true).stream()
                .filter(item -> "regional-stories".equals(item.slug())).findFirst()
                .orElseThrow(() -> invalid("The regional story category is not available."));
        String slug = old == null ? generatedContentSlug(title, "story") : old.slug();
        String state = value.publicationState() == null ? (old == null ? "DRAFT" : old.publicationState()) : value.publicationState();
        StoryWrite expanded = new StoryWrite(slug, title, "", storyText == null ? "" : storyText,
                language.id(), language.name(), storyText, null, null, "ADMIN_CREATED", "PahadiKa", null, null,
                coverId, audioId, coverId == null ? null : title, "UNVERIFIED", state,
                old != null && old.featured(), old == null ? 0 : old.displayOrder(), true,
                List.of(category.id()), old == null ? List.of() : old.relatedStoryIds());
        return saveStory(id, expanded, actor);
    }
    @Transactional
    public void deactivateStory(UUID id) {
        Story old = require(repository.story(id), "STORY_NOT_FOUND", "The story was not found.");
        repository.deactivateStory(id);
        refreshMedia(mediaIds(old));
    }

    private void validateMedia(UUID mediaId, UUID actor, String typePrefix) { validateMedia(mediaId, actor, typePrefix, false); }
    private void validateMedia(UUID mediaId, UUID actor, String typePrefix, boolean existingReference) {
        if (mediaId == null) return;
        List<String> media = existingReference
                ? jdbc.query("SELECT content_type||':'||media_kind FROM media_assets WHERE id=?", (rs, row) -> rs.getString(1), mediaId)
                : jdbc.query("SELECT content_type||':'||media_kind FROM media_assets WHERE id=? AND (owner_id=? OR publication_state='PUBLIC')",
                        (rs, row) -> rs.getString(1), mediaId, actor);
        if (media.isEmpty()) throw invalid("Choose an existing media file that you uploaded or that is already public.");
        String value = media.getFirst();
        if (!value.startsWith(typePrefix)) throw invalid(typePrefix.equals("audio/") ? "Lesson audio must use an audio file." : "Cover art must use an image file.");
        if (value.contains(":COMMUNITY_")) throw invalid("Community submissions must be reviewed through moderation before their media can be reused.");
        if (typePrefix.equals("audio/") && !value.endsWith(":LESSON_AUDIO")) throw invalid("Choose audio uploaded to the lesson audio library.");
        if (typePrefix.equals("image/") && value.endsWith(":PROFILE_IMAGE")) throw invalid("Profile photos cannot be used as public cultural content images.");
    }

    private void refreshMedia(Set<UUID> ids) {
        for (UUID id : ids) if (id != null) jdbc.update("""
                UPDATE media_assets m SET publication_state=CASE WHEN EXISTS(
                    SELECT 1 FROM culture_topics t JOIN culture_categories cc ON cc.id=t.category_id WHERE t.cover_media_id=m.id AND t.active AND t.publication_state='PUBLISHED' AND cc.active
                    UNION ALL SELECT 1 FROM culture_comparisons x LEFT JOIN culture_categories cc ON cc.id=x.category_id WHERE (x.historical_media_id=m.id OR x.present_media_id=m.id) AND x.active AND x.publication_state='PUBLISHED' AND (cc.id IS NULL OR cc.active)
                    UNION ALL SELECT 1 FROM language_lessons l JOIN languages lang ON lang.id=l.language_id JOIN language_categories lc ON lc.id=l.category_id WHERE (l.audio_media_id=m.id OR l.cover_media_id=m.id OR EXISTS(SELECT 1 FROM language_lesson_examples e WHERE e.lesson_id=l.id AND e.audio_media_id=m.id)) AND l.active AND l.publication_state='PUBLISHED' AND lang.active AND lang.publication_state='PUBLISHED' AND lc.active AND lc.publication_state='PUBLISHED'
                    UNION ALL SELECT 1 FROM stories s WHERE (s.cover_media_id=m.id OR s.audio_media_id=m.id) AND s.active AND s.publication_state='PUBLISHED'
                    UNION ALL SELECT 1 FROM homepage_hero_slides h WHERE h.media_asset_id=m.id AND h.active
                    UNION ALL SELECT 1 FROM admin_gallery_media g JOIN community_categories gc ON gc.id=g.category_id WHERE g.media_asset_id=m.id AND g.active AND g.publication_state='PUBLISHED' AND gc.active
                    UNION ALL SELECT 1 FROM festivals f WHERE f.cover_media_id=m.id AND f.active AND f.publication_state='PUBLISHED'
                    UNION ALL SELECT 1 FROM news_items n WHERE n.cover_media_id=m.id AND n.active AND n.publication_state='PUBLISHED'
                    UNION ALL SELECT 1 FROM districts d WHERE d.cover_media_id=m.id AND d.active AND d.publication_state='PUBLISHED'
                    UNION ALL SELECT 1 FROM place_media pm JOIN tourist_places p ON p.id=pm.place_id JOIN districts d ON d.id=p.district_id
                         WHERE pm.media_asset_id=m.id AND pm.active AND p.active AND p.publication_state='PUBLISHED' AND d.active AND d.publication_state='PUBLISHED'
                ) THEN 'PUBLIC' ELSE 'PRIVATE' END WHERE m.id=? AND m.media_kind <> 'PROFILE_IMAGE'
                """, id);
    }

    private Set<UUID> mediaForCultureCategory(UUID id) {
        return new LinkedHashSet<>(jdbc.query("SELECT cover_media_id FROM culture_topics WHERE category_id=? AND cover_media_id IS NOT NULL UNION SELECT historical_media_id FROM culture_comparisons WHERE category_id=? AND historical_media_id IS NOT NULL UNION SELECT present_media_id FROM culture_comparisons WHERE category_id=? AND present_media_id IS NOT NULL",
                (rs, row) -> rs.getObject(1, UUID.class), id, id, id));
    }
    private Set<UUID> mediaForLanguage(UUID id) {
        return new LinkedHashSet<>(jdbc.query("SELECT audio_media_id FROM language_lessons WHERE language_id=? AND audio_media_id IS NOT NULL UNION SELECT cover_media_id FROM language_lessons WHERE language_id=? AND cover_media_id IS NOT NULL",
                (rs, row) -> rs.getObject(1, UUID.class), id, id));
    }
    private Set<UUID> mediaForLanguageCategory(UUID id) {
        return new LinkedHashSet<>(jdbc.query("SELECT audio_media_id FROM language_lessons WHERE category_id=? AND audio_media_id IS NOT NULL UNION SELECT cover_media_id FROM language_lessons WHERE category_id=? AND cover_media_id IS NOT NULL",
                (rs, row) -> rs.getObject(1, UUID.class), id, id));
    }

    private static Set<UUID> mediaIds(Topic value) { Set<UUID> ids = new LinkedHashSet<>(); if (value != null && value.coverMediaId() != null) ids.add(value.coverMediaId()); return ids; }
    private static Set<UUID> mediaIds(Comparison value) { Set<UUID> ids = new LinkedHashSet<>(); if (value != null) { if (value.historicalMediaId() != null) ids.add(value.historicalMediaId()); if (value.presentMediaId() != null) ids.add(value.presentMediaId()); } return ids; }
    private static Set<UUID> mediaIds(Lesson value) { Set<UUID> ids = new LinkedHashSet<>(); if (value != null) { if (value.audioMediaId() != null) ids.add(value.audioMediaId()); if (value.coverMediaId() != null) ids.add(value.coverMediaId()); if (value.examples() != null) value.examples().stream().map(Example::audioMediaId).filter(java.util.Objects::nonNull).forEach(ids::add); } return ids; }
    private static Set<UUID> mediaIds(Story value) { Set<UUID> ids = new LinkedHashSet<>(); if (value != null) { if (value.coverMediaId() != null) ids.add(value.coverMediaId()); if (value.audioMediaId() != null) ids.add(value.audioMediaId()); } return ids; }
    private static List<UUID> unique(List<UUID> values) { return values == null ? List.of() : new ArrayList<>(new LinkedHashSet<>(values)); }

    private static void validateOrder(Integer value) { if (value == null || value < 0) throw invalid("Display order must be zero or greater."); }
    private static void validateUrl(String value) {
        if (clean(value) == null) return;
        try {
            URI uri = URI.create(value.trim());
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null) throw new IllegalArgumentException();
        } catch (IllegalArgumentException exception) { throw invalid("Source URLs must use http or https."); }
    }
    private static String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String generatedContentSlug(String value, String prefix) {
        String normalized = Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (normalized.isBlank()) normalized = prefix;
        normalized = normalized.substring(0, Math.min(normalized.length(), 96));
        return prefix + "-" + normalized + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
    private static <T> T require(T value, String code, String message) { if (value == null) throw new ApiException(HttpStatus.NOT_FOUND, code, message); return value; }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CULTURE_CONTENT", message); }
    private static PageArgs page(int page, int size) {
        if (page < 0 || size < 1 || size > 50) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGE", "Page must be zero or greater and size must be between 1 and 50.");
        return new PageArgs(page, size);
    }
    private record PageArgs(int page, int size) { }
}
