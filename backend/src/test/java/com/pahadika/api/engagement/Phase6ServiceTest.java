package com.pahadika.api.engagement;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.pahadika.api.common.api.ApiException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class Phase6ServiceTest {
    @Test
    void publishedContentLikeIsPersistentUniqueAndReturnsCurrentCount() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        UUID user = UUID.randomUUID(); UUID contribution = UUID.randomUUID();
        when(jdbc.queryForObject(contains("FROM community_submissions s"), eq(Boolean.class), eq(contribution))).thenReturn(true);
        when(jdbc.queryForObject(eq("SELECT count(*) FROM content_likes WHERE content_type=? AND content_id=?"), eq(Long.class), eq("COMMUNITY"), eq(contribution))).thenReturn(1L);
        when(jdbc.queryForObject(contains("SELECT EXISTS(SELECT 1 FROM content_likes WHERE user_id=?"), eq(Boolean.class), eq(user), eq("COMMUNITY"), eq(contribution))).thenReturn(true);
        Phase6Service service = new Phase6Service(jdbc);

        var status = service.setLike(user, "community", contribution, true);

        assertEquals(1, status.likeCount());
        assertTrue(status.liked());
        verify(jdbc).update(contains("ON CONFLICT DO NOTHING"), eq(user), eq("COMMUNITY"), eq(contribution));
    }

    @Test
    void anonymousLikeStatusReturnsCountWithoutAViewerLike() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        UUID topic = UUID.randomUUID();
        when(jdbc.queryForObject(contains("FROM culture_topics t"), eq(Boolean.class), eq(topic))).thenReturn(true);
        when(jdbc.queryForObject(eq("SELECT count(*) FROM content_likes WHERE content_type=? AND content_id=?"), eq(Long.class), eq("CULTURE"), eq(topic))).thenReturn(3L);
        Phase6Service service = new Phase6Service(jdbc);

        var status = service.likeStatus("culture", topic, null);

        assertEquals(3, status.likeCount());
        assertFalse(status.liked());
        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void likeRejectsUnsupportedContentTypesBeforeDatabaseChanges() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        Phase6Service service = new Phase6Service(jdbc);

        assertThrows(ApiException.class, () -> service.setLike(UUID.randomUUID(), "UNKNOWN", UUID.randomUUID(), true));
        verifyNoInteractions(jdbc);
    }

    @Test
    void wishlistSaveIsIdempotentAndOnlyTargetsPublishedStableContent() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        UUID user = UUID.randomUUID(); UUID place = UUID.randomUUID();
        when(jdbc.queryForObject(startsWith("SELECT EXISTS"), eq(Boolean.class), eq(place))).thenReturn(true);
        Phase6Service service = new Phase6Service(jdbc);

        service.saveWishlist(user, "place", place);
        service.saveWishlist(user, "PLACE", place);
        service.saveWishlist(user, "COMMUNITY", place);

        verify(jdbc, times(3)).update(contains("ON CONFLICT DO NOTHING"), any(Object[].class));
        assertThrows(ApiException.class, () -> service.saveWishlist(user, "UNKNOWN", place));
    }

    @Test
    void publicSearchUsesOneBoundedDatabaseQueryAndRejectsShortTerms() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        doReturn(List.of()).when(jdbc).query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), any(Object[].class));
        Phase6Service service = new Phase6Service(jdbc);

        assertTrue(service.search("Jageshwar").isEmpty());

        verify(jdbc, times(1)).query(contains("LIMIT 90"), any(org.springframework.jdbc.core.RowMapper.class), any(Object[].class));
        assertThrows(ApiException.class, () -> service.search("x"));
        verifyNoMoreInteractions(jdbc);
    }

    @Test
    void feedbackRateLimitStopsSixthMessageForOneAddress() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        Phase6Service service = new Phase6Service(jdbc);
        var request = new Phase6Dtos.FeedbackWrite("FEEDBACK", "Reader", "reader@example.test", "Lesson page feedback", "SUGGESTION", null, null,
                "The language lesson page could use a little more context.");

        for (int index = 0; index < 5; index++) service.submitFeedback(request, UUID.randomUUID(), "127.0.0.22");

        ApiException limited = assertThrows(ApiException.class, () -> service.submitFeedback(request, UUID.randomUUID(), "127.0.0.22"));
        assertEquals(429, limited.status().value());
        verify(jdbc, times(5)).queryForObject(startsWith("INSERT INTO feedback_submissions"), eq(UUID.class), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }
}
