package com.pahadika.api.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class AdminDeskDtos {
    private AdminDeskDtos() { }

    public record GalleryCategory(UUID id, String slug, String name) { }
    public record GalleryItem(UUID id, UUID mediaId, String mediaUrl, String mediaType, UUID categoryId,
            String categoryName, String caption, String title, String description, UUID thumbnailMediaId,
            String thumbnailUrl, String publicationState, boolean active) { }
    public record GalleryWrite(@NotNull UUID mediaId, @NotNull UUID categoryId, @Size(max = 500) String caption,
            @Size(max = 220) String title, @Size(max = 5000) String description, UUID thumbnailMediaId,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState) { }

    public record Festival(UUID id, String slug, String name, String region, UUID districtId, String districtName,
            String festivalDate, String dateNotes, String description, UUID coverMediaId,
            String publicationState, boolean active) { }
    public record FestivalWrite(@NotBlank @Size(max = 180) String name, @Size(max = 180) String region,
            UUID districtId, String festivalDate, @Size(max = 1000) String dateNotes,
            @NotBlank @Size(max = 12000) String description, UUID coverMediaId,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState) { }

    public record NewsItem(UUID id, String slug, String title, String summary, String content, String sourceUrl,
            UUID coverMediaId, boolean pinned, Integer pinRank, String publicationState, boolean active) { }
    public record NewsWrite(@NotBlank @Size(max = 220) String title, @Size(max = 800) String summary,
            @NotBlank @Size(max = 50000) String content, @Size(max = 800) String sourceUrl,
            UUID coverMediaId, boolean pinned,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState) { }

    public record QuizCategory(UUID id, String slug, String name) { }
    public record QuizOptionWrite(@NotBlank @Size(max = 1000) String text, @NotNull Boolean correct) { }
    public record QuizQuestionWrite(@NotNull UUID categoryId,
            @NotBlank @Pattern(regexp = "EASY|MEDIUM|HARD") String difficulty,
            @NotBlank @Size(max = 4000) String question, @Size(max = 12000) String explanation,
            @NotBlank @Pattern(regexp = "DRAFT|PUBLISHED") String publicationState,
            @NotEmpty @Size(min = 2, max = 8) List<@Valid QuizOptionWrite> options) { }
    public record QuizBatchWrite(@NotEmpty @Size(max = 30) List<@Valid QuizQuestionWrite> questions) { }
    public record QuizOption(UUID id, String text, boolean correct) { }
    public record QuizQuestion(UUID id, UUID categoryId, String categoryName, String difficulty,
            String question, String explanation, String publicationState, boolean active, List<QuizOption> options) { }
    public record PublicQuizOption(UUID id, String text) { }
    public record PublicQuizQuestion(UUID id, String categoryName, String difficulty,
            String question, List<PublicQuizOption> options) { }
    public record QuizStartRequest(UUID categoryId,
            @NotBlank @Pattern(regexp = "EASY|MEDIUM|HARD|MIX") String difficulty) { }
    public record QuizSessionStart(UUID sessionId, int requestedQuestionCount, int totalQuestions,
            String message, List<PublicQuizQuestion> questions) { }
    public record QuizAnswerWrite(@NotNull UUID questionId, @NotNull UUID optionId) { }
    public record QuizAttemptWrite(@NotNull UUID sessionId, @Size(max = 10) List<@Valid QuizAnswerWrite> answers) { }
    public record QuizResultOption(String text, boolean correct, boolean selected) { }
    public record QuizAnswerResult(UUID questionId, String question, String selectedOption,
            String correctOption, boolean answered, boolean correct, String explanation,
            List<QuizResultOption> options) { }
    public record QuizAttemptResult(UUID attemptId, int score, int total, int correct, int incorrect,
            int unanswered, int percentage, String performanceMessage, List<QuizAnswerResult> answers) { }
}
