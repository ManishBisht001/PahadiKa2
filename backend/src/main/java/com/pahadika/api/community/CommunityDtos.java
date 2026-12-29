package com.pahadika.api.community;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class CommunityDtos {
    private CommunityDtos() { }

    public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) { }

    public record GalleryItem(UUID id, String title, String description, String contributionType, String mediaType,
            UUID categoryId, String categorySlug, String categoryName, long likeCount, long usefulCount, boolean useful,
            UUID districtId, String districtSlug, String districtName, UUID locationId, String locationSlug,
            String locationName, UUID mediaId, String mediaUrl, String contributorDisplayName,
            String sourceName, String sourceUrl, OffsetDateTime publishedAt) { }

    public record SubmissionSummary(UUID id, UUID contributorId, String contributorDisplayName, UUID categoryId,
            String categoryName, String title,
            String contributionType, String mediaType, UUID districtId, String districtSlug, String districtName,
            UUID locationId, String locationSlug, String locationName, UUID mediaId, String mediaUrl,
            String status, boolean published, OffsetDateTime createdAt, OffsetDateTime updatedAt,
            OffsetDateTime publishedAt, String moderationFeedback) { }

    public record ModerationEvent(UUID id, UUID moderatorId, String moderatorDisplayName, String action,
            String fromStatus, String toStatus, String reason, OffsetDateTime createdAt) { }

    public record SubmissionDetail(SubmissionSummary submission, String description, String sourceName,
            String sourceUrl, boolean rightsDeclared, boolean consentConfirmed, UUID storyLanguageId,
            String storyLanguageName, String hindiTranslation, String englishTranslation,
            UUID coverMediaId, String coverMediaUrl, List<ModerationEvent> history) { }

    public record CommunityCategory(UUID id, String slug, String name, String description, int displayOrder, boolean active) { }

    public record CommunityCategoryWrite(@NotBlank @Size(max = 140) String name,
            @Size(max = 800) String description, @NotNull Integer displayOrder, @NotNull Boolean active) { }

    public record CommunityStory(UUID id, String title, String languageSlug, String languageName,
            String storyText, String hindiTranslation, String englishTranslation,
            UUID audioMediaId, String audioUrl, UUID coverMediaId, String coverMediaUrl,
            String contributorDisplayName, OffsetDateTime publishedAt) { }

    public record Engagement(long likeCount, boolean liked, boolean saved) { }
    public record UsefulEngagement(long usefulCount, boolean useful) { }

    public record SubmissionWrite(
            @NotBlank @Size(max = 180) String title,
            @NotBlank @Size(max = 12000) String description,
            @NotBlank @Pattern(regexp = "PHOTO|VIDEO|STORY|TRADITION|FESTIVAL|FOOD|PLACE|HERITAGE|OTHER|EXPERIENCE",
                    message = "Choose a supported contribution type.") String contributionType,
            UUID districtId,
            UUID locationId,
            UUID mediaId,
            @Size(max = 180) String sourceName,
            @Size(max = 800) String sourceUrl,
            @NotNull Boolean rightsDeclared,
            @NotNull Boolean consentConfirmed,
            UUID categoryId,
            UUID storyLanguageId,
            @Size(max = 50000) String hindiTranslation,
            @Size(max = 50000) String englishTranslation,
            UUID coverMediaId) { }

    public record ReviewRequest(@Size(max = 2000) String reason) { }

    public record UploadResult(UUID id, String mediaType, String publicationState) { }

    public record SubmissionRecord(UUID id, UUID contributorId, String status, boolean published, UUID mediaId) { }
}
