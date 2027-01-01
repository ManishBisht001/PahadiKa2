package com.pahadika.api.community;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.community.CommunityDtos.Engagement;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class CommunityEngagementServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final CommunityRepository repository = mock(CommunityRepository.class);
    private final CommunityEngagementService service = new CommunityEngagementService(jdbc, repository);

    @Test
    void communityLikeIsIdempotentAndCanBeRemoved() {
        UUID experienceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(repository.publicGalleryMedia(experienceId)).thenReturn(true);
        when(jdbc.queryForObject(eq("SELECT count(*) FROM content_likes WHERE content_type='COMMUNITY' AND content_id=?"), eq(Long.class), eq(experienceId))).thenReturn(1L, 0L);
        when(jdbc.queryForObject(eq("SELECT EXISTS(SELECT 1 FROM content_likes WHERE user_id=? AND content_type='COMMUNITY' AND content_id=?)"), eq(Boolean.class), eq(userId), eq(experienceId))).thenReturn(true, false);

        Engagement current = service.like(experienceId, userId, true);
        Engagement removed = service.like(experienceId, userId, false);

        assertEquals(1, current.likeCount());
        assertTrue(current.liked());
        assertEquals(0, removed.likeCount());
        org.junit.jupiter.api.Assertions.assertFalse(removed.liked());
        verify(jdbc).update(contains("ON CONFLICT DO NOTHING"), eq(userId), eq(experienceId));
        verify(jdbc).update(eq("DELETE FROM content_likes WHERE user_id=? AND content_type='COMMUNITY' AND content_id=?"), eq(userId), eq(experienceId));
    }

    @Test
    void communityLikeRequiresPublishedMedia() {
        UUID id = UUID.randomUUID();
        when(repository.publicGalleryMedia(id)).thenReturn(false);

        assertThrows(ApiException.class, () -> service.like(id, UUID.randomUUID(), true));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

}
