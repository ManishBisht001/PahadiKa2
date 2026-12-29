package com.pahadika.api.community;

import static com.pahadika.api.community.CommunityDtos.*;

import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/community/submissions")
@PreAuthorize("@permissionAuthorizationService.has('content.moderate') or @permissionAuthorizationService.has('content.manage')")
public class AdminCommunityController {
    private final CommunityService community;
    public AdminCommunityController(CommunityService community) { this.community = community; }

    @GetMapping
    public PageResponse<SubmissionSummary> queue(@RequestParam(defaultValue = "PENDING") String status,
            @RequestParam(required = false) String district, @RequestParam(required = false) String category,
            @RequestParam(required = false) String mediaType, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return community.reviewQueue(status, district, category, mediaType, page, size);
    }

    @GetMapping("/{id}")
    public SubmissionDetail detail(@PathVariable UUID id) { return community.adminSubmission(id); }

    @org.springframework.web.bind.annotation.PutMapping("/{id}")
    public SubmissionDetail edit(@PathVariable UUID id, @Valid @RequestBody SubmissionWrite body,
            JwtAuthenticationToken principal) {
        return community.editByModerator(id, actor(principal), body);
    }

    @PostMapping("/{id}/approve")
    public SubmissionDetail approve(@PathVariable UUID id, @Valid @RequestBody(required = false) ReviewRequest body,
            JwtAuthenticationToken principal) {
        return community.approve(id, actor(principal), reason(body));
    }

    @PostMapping("/{id}/reject")
    public SubmissionDetail reject(@PathVariable UUID id, @Valid @RequestBody(required = false) ReviewRequest body,
            JwtAuthenticationToken principal) {
        return community.reject(id, actor(principal), reason(body));
    }

    @PostMapping("/{id}/request-changes")
    public SubmissionDetail requestChanges(@PathVariable UUID id, @Valid @RequestBody(required = false) ReviewRequest body,
            JwtAuthenticationToken principal) {
        return community.requestChanges(id, actor(principal), reason(body));
    }

    @PostMapping("/{id}/unpublish")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public SubmissionDetail unpublish(@PathVariable UUID id, @Valid @RequestBody(required = false) ReviewRequest body,
            JwtAuthenticationToken principal) {
        return community.unpublish(id, actor(principal), reason(body));
    }

    @PostMapping("/{id}/publish")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public SubmissionDetail publish(@PathVariable UUID id, @Valid @RequestBody(required = false) ReviewRequest body,
            JwtAuthenticationToken principal) {
        return community.publish(id, actor(principal), reason(body));
    }

    private static UUID actor(JwtAuthenticationToken principal) { return UUID.fromString(principal.getToken().getSubject()); }
    private static String reason(ReviewRequest body) { return body == null ? null : body.reason(); }
}
