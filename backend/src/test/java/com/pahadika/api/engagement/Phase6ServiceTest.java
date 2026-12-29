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
    void wishlistSaveIsIdempotentAndOnlyTargetsPublishedStableContent() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        UUID user = UUID.randomUUID(); UUID place = UUID.randomUUID();
        when(jdbc.queryForObject(startsWith("SELECT EXISTS"), eq(Boolean.class), eq(place))).thenReturn(true);
        Phase6Service service = new Phase6Service(jdbc);

        service.saveWishlist(user, "place", place);
        service.saveWishlist(user, "PLACE", place);

        verify(jdbc, times(2)).update(contains("ON CONFLICT DO NOTHING"), any(Object[].class));
        assertThrows(ApiException.class, () -> service.saveWishlist(user, "COMMUNITY", place));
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
        var request = new Phase6Dtos.FeedbackWrite("FEEDBACK", "Reader", "reader@example.test", null, null,
                "The language lesson page could use a little more context.");

        for (int index = 0; index < 5; index++) service.submitFeedback(request, UUID.randomUUID(), "127.0.0.22");

        ApiException limited = assertThrows(ApiException.class, () -> service.submitFeedback(request, UUID.randomUUID(), "127.0.0.22"));
        assertEquals(429, limited.status().value());
        verify(jdbc, times(5)).queryForObject(startsWith("INSERT INTO feedback_submissions"), eq(UUID.class), any(), any(), any(), any(), any(), any(), any());
    }
}
