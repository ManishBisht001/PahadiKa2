package com.pahadika.api.culture;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class CultureDtos {
    private CultureDtos() { }

    public record Page<T>(List<T> items, int page, int size, long totalElements, int totalPages) { }
    public record Category(UUID id, String slug, String name, String description, int displayOrder, boolean active) { }
    public record Topic(UUID id, UUID categoryId, String categorySlug, String categoryName, String slug, String title,
            String introduction, String body, UUID coverMediaId, String coverImageUrl, String coverAltText,
            String sourceName, String sourceUrl, String contentStatus, String publicationState, boolean featured,
            int displayOrder, boolean active, List<UUID> relatedTopicIds) { }
    public record Comparison(UUID id, UUID categoryId, String categoryName, String slug, String title,
            String historicalLabel, String presentLabel, String historicalDescription, String presentDescription,
            UUID historicalMediaId, String historicalImageUrl, UUID presentMediaId, String presentImageUrl,
            String evidenceNote, String editorialNote, String sourceName, String sourceUrl, String contentStatus,
            String publicationState, boolean featured, int displayOrder, boolean active) { }
    public record Language(UUID id, String slug, String name, String context, String writingSystemNote,
            String sourceName, String sourceUrl, String contentStatus, String publicationState, int displayOrder,
            boolean active) { }
    public record LanguageCategory(UUID id, UUID languageId, String languageSlug, String slug, String name,
            String description, int displayOrder, String publicationState, boolean active) { }
    public record Example(UUID id, int displayOrder, String nativeScript, String romanTransliteration,
            String hindiTranslation, String englishTranslation, UUID audioMediaId, String audioUrl) { }
    public record Lesson(UUID id, UUID languageId, String languageSlug, String languageName, UUID categoryId,
            String categorySlug, String categoryName, String slug, String title, String difficulty,
            String description, String nativeScript, String romanTransliteration, String hindiTranslation,
            String englishTranslation, UUID audioMediaId, String audioUrl, UUID coverMediaId, String coverImageUrl,
            String contentStatus, String sourceName, String sourceUrl, String publicationState, boolean featured,
            int sequenceOrder, boolean active, List<Example> examples) { }
    public record StoryCategory(UUID id, String slug, String name, String description, int displayOrder, boolean active) { }
    public record Story(UUID id, String slug, String title, String introduction, String content,
            UUID originalLanguageId, String originalLanguageName, String originalLanguageLabel,
            String originalLanguageContent, String hindiTranslation, String englishTranslation,
            String storyType, String attribution, String sourceName, String sourceUrl,
            UUID coverMediaId, String coverImageUrl, UUID audioMediaId, String audioUrl,
            String coverAltText, String contentStatus,
            String publicationState, boolean featured, int displayOrder, boolean active,
            List<StoryCategory> categories, List<UUID> relatedStoryIds) { }

    public record CategoryWrite(
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 100) String slug,
            @NotBlank @Size(max = 140) String name, @Size(max = 800) String description,
            @NotNull Integer displayOrder, @NotNull Boolean active) { }

    public record TopicWrite(
            @NotNull UUID categoryId,
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 120) String slug,
            @NotBlank @Size(max = 180) String title, @Size(max = 1200) String introduction,
            @NotNull String body, UUID coverMediaId, @Size(max = 300) String coverAltText,
            @Size(max = 180) String sourceName, @Size(max = 800) String sourceUrl,
            @NotBlank @Pattern(regexp = "UNVERIFIED|NEEDS_REVIEW|VERIFIED|COMMUNITY_REVIEWED") String contentStatus,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            @NotNull Boolean featured, @NotNull Integer displayOrder, @NotNull Boolean active,
            @Size(max = 20) List<UUID> relatedTopicIds) { }

    public record ComparisonWrite(
            UUID categoryId,
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 120) String slug,
            @NotBlank @Size(max = 180) String title, @NotBlank @Size(max = 100) String historicalLabel,
            @NotBlank @Size(max = 100) String presentLabel, @NotBlank @Size(max = 12000) String historicalDescription,
            @NotBlank @Size(max = 12000) String presentDescription, UUID historicalMediaId, UUID presentMediaId,
            @Size(max = 12000) String evidenceNote, @Size(max = 12000) String editorialNote,
            @Size(max = 180) String sourceName, @Size(max = 800) String sourceUrl,
            @NotBlank @Pattern(regexp = "UNVERIFIED|NEEDS_REVIEW|VERIFIED|COMMUNITY_REVIEWED") String contentStatus,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            @NotNull Boolean featured, @NotNull Integer displayOrder, @NotNull Boolean active) { }

    public record LanguageWrite(
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 100) String slug,
            @NotBlank @Size(max = 140) String name, @Size(max = 12000) String context,
            @Size(max = 1000) String writingSystemNote, @Size(max = 180) String sourceName,
            @Size(max = 800) String sourceUrl,
            @NotBlank @Pattern(regexp = "UNVERIFIED|NEEDS_REVIEW|VERIFIED|COMMUNITY_REVIEWED") String contentStatus,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            @NotNull Integer displayOrder, @NotNull Boolean active) { }

    public record LanguageCategoryWrite(
            @NotNull UUID languageId,
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 100) String slug,
            @NotBlank @Size(max = 140) String name, @Size(max = 800) String description,
            @NotNull Integer displayOrder,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState, @NotNull Boolean active) { }

    public record ExampleWrite(@Size(max = 4000) String nativeScript, @Size(max = 4000) String romanTransliteration,
            @Size(max = 4000) String hindiTranslation, @Size(max = 4000) String englishTranslation, UUID audioMediaId) { }

    public record LessonWrite(
            @NotNull UUID languageId, @NotNull UUID categoryId,
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 120) String slug,
            @NotBlank @Size(max = 180) String title,
            @NotBlank @Pattern(regexp = "BEGINNER|INTERMEDIATE|ADVANCED") String difficulty,
            @Size(max = 2000) String description, @Size(max = 12000) String nativeScript,
            @Size(max = 12000) String romanTransliteration, @Size(max = 12000) String hindiTranslation,
            @Size(max = 12000) String englishTranslation, UUID audioMediaId, UUID coverMediaId,
            @NotBlank @Pattern(regexp = "UNVERIFIED|NEEDS_REVIEW|VERIFIED|COMMUNITY_REVIEWED") String contentStatus,
            @Size(max = 180) String sourceName, @Size(max = 800) String sourceUrl,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            @NotNull Boolean featured, @NotNull Integer sequenceOrder, @NotNull Boolean active,
            @Size(max = 40) List<@Valid ExampleWrite> examples) { }

    public record SimpleLessonWrite(
            @NotNull UUID categoryId,
            @NotBlank @Size(max = 12000) String sentence,
            @NotBlank @Size(max = 12000) String hindiMeaning,
            @Size(max = 12000) String englishMeaning,
            @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            UUID audioMediaId, @Size(max = 40) List<@Valid ExampleWrite> examples) { }

    public record StoryCategoryWrite(
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 100) String slug,
            @NotBlank @Size(max = 140) String name, @Size(max = 800) String description,
            @NotNull Integer displayOrder, @NotNull Boolean active) { }

    public record StoryWrite(
            @NotBlank @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*") @Size(max = 140) String slug,
            @NotBlank @Size(max = 220) String title, @Size(max = 1600) String introduction,
            @NotBlank @Size(max = 50000) String content, UUID originalLanguageId,
            @Size(max = 140) String originalLanguageLabel, @Size(max = 50000) String originalLanguageContent,
            @Size(max = 50000) String hindiTranslation, @Size(max = 50000) String englishTranslation,
            @NotBlank @Pattern(regexp = "DOCUMENTED_TRADITION|COMMUNITY_SUBMITTED|ADAPTED|FICTIONAL|ADMIN_CREATED") String storyType,
            @Size(max = 1000) String attribution, @Size(max = 180) String sourceName,
            @Size(max = 800) String sourceUrl, UUID coverMediaId, UUID audioMediaId, @Size(max = 300) String coverAltText,
            @NotBlank @Pattern(regexp = "UNVERIFIED|NEEDS_REVIEW|VERIFIED|COMMUNITY_REVIEWED") String contentStatus,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            @NotNull Boolean featured, @NotNull Integer displayOrder, @NotNull Boolean active,
            @Size(max = 20) List<UUID> categoryIds, @Size(max = 20) List<UUID> relatedStoryIds) { }

    /** Inputs for the non-technical admin desk; internal fields are generated by the service. */
    public record SimpleTopicWrite(@NotNull UUID categoryId, @NotBlank @Size(max = 180) String title,
            @NotBlank @Size(max = 50000) String content, UUID coverMediaId,
            @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState) { }

    public record SimpleStoryWrite(@NotNull UUID languageId, @Size(max = 50000) String storyText,
            UUID audioMediaId, UUID coverMediaId, @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState) { }
}
