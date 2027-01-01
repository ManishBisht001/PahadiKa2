package com.pahadika.api.engagement;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class Phase6Dtos {
    private Phase6Dtos() { }
    public record WishlistItem(String contentType, UUID contentId, String title, String summary, String imageUrl, String mediaType, String href, OffsetDateTime savedAt) { }
    public record LikeStatus(long likeCount, boolean liked) { }
    public record SearchResult(String contentType, UUID id, String title, String summary, String href, String imageUrl) { }
    public record QuizAttempt(UUID id, int score, int total, int percentage, String category, String difficulty, OffsetDateTime completedAt) { }
    public record Achievement(String code, String title, String description, boolean earned, OffsetDateTime earnedAt) { }
    public record QuizOverview(long completedCount, long correctAnswers, long questionCount, int accuracy, List<QuizAttempt> attempts, List<Achievement> achievements) { }
    public record LeaderboardRow(int rank, UUID userId, String displayName, long completedCount, int accuracy) { }
    public record ActivityOverview(long savedItems, long quizCount, long feedbackCount, long communitySubmissions) { }
    public record FeedbackWrite(@NotBlank @Pattern(regexp = "FEEDBACK|REPORT|CONTACT") String type,
            @Size(max = 120) String name, @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 180) String subject,
            @NotBlank @Pattern(regexp = "WEBSITE_ISSUE|CONTENT_CORRECTION|SUGGESTION|GENERAL") String category,
            @Pattern(regexp = "PLACE|STORY|FESTIVAL|NEWS|LESSON|CULTURE|GALLERY|COMMUNITY") String targetType,
            UUID targetId, @NotBlank @Size(min = 10, max = 5000) String message) { }
    public record FeedbackItem(UUID id, UUID userId, String type, String subject, String category, String name, String email, String targetType,
            UUID targetId, String message, String status, OffsetDateTime createdAt, OffsetDateTime reviewedAt) { }
    public record FeedbackStatus(@NotBlank @Pattern(regexp = "NEW|REVIEWED|RESOLVED|DISMISSED") String status) { }
}
