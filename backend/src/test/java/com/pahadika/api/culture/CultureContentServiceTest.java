package com.pahadika.api.culture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.culture.CultureDtos.Category;
import com.pahadika.api.culture.CultureDtos.Language;
import com.pahadika.api.culture.CultureDtos.LanguageCategory;
import com.pahadika.api.culture.CultureDtos.LessonWrite;
import com.pahadika.api.culture.CultureDtos.StoryCategory;
import com.pahadika.api.culture.CultureDtos.StoryWrite;
import com.pahadika.api.culture.CultureDtos.TopicWrite;
import com.pahadika.api.culture.CultureDtos.SimpleStoryWrite;
import com.pahadika.api.culture.CultureDtos.SimpleTopicWrite;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

class CultureContentServiceTest {
    private final CultureRepository repository = mock(CultureRepository.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final CultureContentService service = new CultureContentService(repository, jdbc);

    @Test
    void rejectsInvalidPaginationBeforeQueryingRepository() {
        ApiException error = assertThrows(ApiException.class, () -> service.topics(null, null, false, 0, 51, false));
        assertEquals(HttpStatus.BAD_REQUEST, error.status());
        verifyNoInteractions(repository, jdbc);
    }

    @Test
    void cannotPublishTopicInsideInactiveCategory() {
        UUID categoryId = UUID.randomUUID();
        when(repository.cultureCategory(categoryId)).thenReturn(new Category(categoryId, "craft", "Craft", "", 0, false));
        TopicWrite draft = new TopicWrite(categoryId, "handwork", "Handwork", "", "", null, "", null, null,
                "NEEDS_REVIEW", "PUBLISHED", false, 0, true, List.of());

        ApiException error = assertThrows(ApiException.class, () -> service.saveTopic(null, draft, UUID.randomUUID()));
        assertEquals("INVALID_CULTURE_CONTENT", error.code());
        verify(repository, never()).saveTopic(null, draft);
        verifyNoInteractions(jdbc);
    }

    @Test
    void lessonCategoryMustBelongToItsSelectedLanguage() {
        UUID languageId = UUID.randomUUID(), otherLanguageId = UUID.randomUUID(), categoryId = UUID.randomUUID();
        when(repository.language(languageId)).thenReturn(new Language(languageId, "garhwali", "Garhwali", "", "", null, null, "UNVERIFIED", "PUBLISHED", 0, true));
        when(repository.languageCategory(categoryId)).thenReturn(new LanguageCategory(categoryId, otherLanguageId, "kumaoni", "greetings", "Greetings", "", 0, "PUBLISHED", true));
        LessonWrite lesson = new LessonWrite(languageId, categoryId, "greeting", "Greeting", "BEGINNER", "", null, null, null, null,
                null, null, "UNVERIFIED", null, null, "DRAFT", false, 0, true, List.of());

        ApiException error = assertThrows(ApiException.class, () -> service.saveLesson(null, lesson, UUID.randomUUID()));
        assertEquals("INVALID_CULTURE_CONTENT", error.code());
        verify(repository, never()).saveLesson(null, lesson);
        verifyNoInteractions(jdbc);
    }

    @Test
    void documentedStoryNeedsVerifiedSourceBeforePublishing() {
        UUID categoryId = UUID.randomUUID();
        when(repository.storyCategories(true)).thenReturn(List.of(new StoryCategory(categoryId, "folk-tales", "Folk Tales", "", 0, true)));
        StoryWrite story = new StoryWrite("old-tale", "Old tale", "", "Story text", null, null, null, null, null,
                "DOCUMENTED_TRADITION", "Attributed community account", null, null, null, null, null, "NEEDS_REVIEW", "PUBLISHED",
                false, 0, true, List.of(categoryId), List.of());

        ApiException error = assertThrows(ApiException.class, () -> service.saveStory(null, story, UUID.randomUUID()));
        assertEquals("INVALID_CULTURE_CONTENT", error.code());
        verify(repository, never()).saveStory(null, story);
        verifyNoInteractions(jdbc);
    }

    @Test
    void simpleTopicGeneratesTechnicalFieldsAndKeepsTheEditorInputSmall() {
        UUID categoryId = UUID.randomUUID();
        when(repository.cultureCategory(categoryId)).thenReturn(new Category(categoryId, "traditions", "Traditions", "", 0, true));
        when(repository.saveTopic(org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.any(TopicWrite.class))).thenReturn(null);

        service.saveSimpleTopic(null, new SimpleTopicWrite(categoryId, "Local Craft", "A short account.", null, "PUBLISHED"), UUID.randomUUID());

        verify(repository).saveTopic(org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.argThat(value ->
                value.slug().startsWith("topic-local-craft-") && value.title().equals("Local Craft")
                        && value.body().equals("A short account.") && value.sourceName() == null
                        && value.sourceUrl() == null && value.publicationState().equals("PUBLISHED")));
    }

    @Test
    void adminStoryCanPublishWithoutAskingForAStoryTitleOrSourceFields() {
        UUID languageId = UUID.randomUUID(), categoryId = UUID.randomUUID();
        when(repository.language(languageId)).thenReturn(new Language(languageId, "garhwali", "Garhwali", "", "", null, null,
                "UNVERIFIED", "PUBLISHED", 0, true));
        when(repository.storyCategories(true)).thenReturn(List.of(new StoryCategory(categoryId, "regional-stories", "Regional Stories", "", 4, true)));
        when(repository.saveStory(org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.any(StoryWrite.class))).thenReturn(null);

        service.saveSimpleStory(null, new SimpleStoryWrite(languageId, "Story text", null, null, "PUBLISHED"), UUID.randomUUID());

        verify(repository).saveStory(org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.argThat(value ->
                value.storyType().equals("ADMIN_CREATED") && value.publicationState().equals("PUBLISHED")
                        && value.originalLanguageId().equals(languageId) && value.content().equals("Story text")
                        && value.attribution().equals("PahadiKa") && value.sourceName() == null && value.sourceUrl() == null));
    }
}
