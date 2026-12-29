package com.pahadika.api.community;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class CommunityAuthorizationTest {
    @Test
    void moderationQueueAllowsOnlyExistingModeratorOrContentManagementPermissions() {
        PreAuthorize guard = AdminCommunityController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(guard);
        assertTrue(guard.value().contains("content.moderate"));
        assertTrue(guard.value().contains("content.manage"));
    }

    @Test
    void publishAndUnpublishRequireContentManagementPermission() throws Exception {
        for (String action : new String[]{"publish", "unpublish"}) {
            PreAuthorize guard = AdminCommunityController.class
                    .getMethod(action, UUID.class, CommunityDtos.ReviewRequest.class, JwtAuthenticationToken.class)
                    .getAnnotation(PreAuthorize.class);
            assertNotNull(guard);
            assertTrue(guard.value().contains("content.manage"));
        }
    }
}
