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
import com.pahadika.api.community.CommunityDtos.UsefulEngagement;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class CommunityEngagementServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final CommunityRepository repository = mock(CommunityRepository.class);
    private final CommunityEngagementService service = new CommunityEngagementService(jdbc, repository);

    @Test
    void usefulVoteIsIdempotentAndCanBeRemoved() {
        UUID experienceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        when(repository.publicExperience(experienceId)).thenReturn(true);
        when(jdbc.queryForObject(eq(containsUsefulCount()), eq(Long.class), eq(experienceId))).thenReturn(1L, 0L);
        when(jdbc.queryForObject(eq(startsUsefulExists()), eq(Boolean.class), eq(userId), eq(experienceId))).thenReturn(true, false);

        UsefulEngagement current = service.setUseful(experienceId, userId, true);
        UsefulEngagement removed = service.setUseful(experienceId, userId, false);

        assertEquals(1, current.usefulCount());
        assertTrue(current.useful());
        assertEquals(0, removed.usefulCount());
        org.junit.jupiter.api.Assertions.assertFalse(removed.useful());
        verify(jdbc).update(contains("ON CONFLICT DO NOTHING"), eq(userId), eq(experienceId));
        verify(jdbc).update(eq("DELETE FROM community_experience_useful_votes WHERE user_id=? AND submission_id=?"), eq(userId), eq(experienceId));
    }

    @Test
    void usefulVotingRequiresAPublishedExperience() {
        UUID id = UUID.randomUUID();
        when(repository.publicExperience(id)).thenReturn(false);

        assertThrows(ApiException.class, () -> service.setUseful(id, UUID.randomUUID(), true));

        verify(jdbc, never()).update(anyString(), any(Object[].class));
    }

    private static String containsUsefulCount() { return "SELECT count(*) FROM community_experience_useful_votes WHERE submission_id=?"; }
    private static String startsUsefulExists() { return "SELECT EXISTS(SELECT 1 FROM community_experience_useful_votes WHERE user_id=? AND submission_id=?)"; }
}
