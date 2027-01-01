package com.pahadika.api.community;

import static com.pahadika.api.community.CommunityDtos.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.community.CommunityRepository.MediaAttachment;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CommunityServiceTest {
    private final CommunityRepository repository = mock(CommunityRepository.class);
    private final CommunityService service = new CommunityService(repository);

    @Test
    void experienceContributionTypePassesRequestValidation() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        SubmissionWrite body = new SubmissionWrite("A place visit", "A detailed visit note.", "EXPERIENCE",
                UUID.randomUUID(), UUID.randomUUID(), null, null, null, true, true, UUID.randomUUID(),
                null, null, null, null);

        assertTrue(validator.validate(body).stream().noneMatch(violation -> "contributionType".equals(violation.getPropertyPath().toString())));
    }

    @Test
    void mySubmissionsDefaultsToApprovedAndSupportsNeedsAttentionFilter() {
        UUID user = UUID.randomUUID();
        PageResponse<SubmissionSummary> approved = new PageResponse<>(List.of(), 0, 20, 0, 0);
        when(repository.mySubmissions(user, "APPROVED", 0, 20)).thenReturn(approved);
        when(repository.mySubmissions(user, "NEEDS_ATTENTION", 0, 20)).thenReturn(approved);

        assertSame(approved, service.mySubmissions(user, 0, 20));
        assertSame(approved, service.mySubmissions(user, "NEEDS_ATTENTION", 0, 20));
    }

    @Test
    void newTextSubmissionStartsPendingAndRecordsItsCreation() {
        UUID user = UUID.randomUUID(), district = UUID.randomUUID(), id = UUID.randomUUID();
        SubmissionWrite body = write("STORY", district, null, null, true, true);
        allowCategoryAndLanguage(body);
        when(repository.districtAvailable(district)).thenReturn(true);
        when(repository.create(user, body, "TEXT")).thenReturn(id);
        when(repository.detail(id)).thenReturn(detail(id, user, "PENDING", false));

        SubmissionDetail result = service.submit(user, body);

        assertEquals("PENDING", result.submission().status());
        assertFalse(result.submission().published());
        verify(repository).addHistory(id, user, "SUBMITTED", null, "PENDING", null);
        verify(repository, never()).setMediaPublication(any(), anyString());
    }

    @Test
    void textOnlyPlaceExperienceStartsPendingAndKeepsItsSelectedPlace() {
        UUID user = UUID.randomUUID(), district = UUID.randomUUID(), location = UUID.randomUUID(), id = UUID.randomUUID();
        SubmissionWrite body = write("EXPERIENCE", district, location, null, true, true);
        allowCategoryAndLanguage(body);
        when(repository.districtAvailable(district)).thenReturn(true);
        when(repository.locationAvailable(district, location)).thenReturn(true);
        when(repository.create(user, body, "TEXT")).thenReturn(id);
        when(repository.detail(id)).thenReturn(detail(id, user, "PENDING", false));

        SubmissionDetail result = service.submit(user, body);

        assertEquals("PENDING", result.submission().status());
        verify(repository).create(eq(user), argThat(value -> location.equals(value.locationId())), eq("TEXT"));
        verify(repository).addHistory(id, user, "SUBMITTED", null, "PENDING", null);
    }

    @Test
    void photoSubmissionRequiresOwnedPrivateCommunityPhoto() {
        UUID user = UUID.randomUUID(), district = UUID.randomUUID(), mediaId = UUID.randomUUID(), id = UUID.randomUUID();
        SubmissionWrite body = write("PHOTO", district, null, mediaId, true, true);
        allowCategoryAndLanguage(body);
        when(repository.districtAvailable(district)).thenReturn(true);
        when(repository.media(mediaId, null)).thenReturn(new MediaAttachment(mediaId, user, "COMMUNITY_PHOTO", "PRIVATE", false));
        when(repository.create(user, body, "PHOTO")).thenReturn(id);
        when(repository.detail(id)).thenReturn(detail(id, user, "PENDING", false));

        service.submit(user, body);

        verify(repository).create(user, body, "PHOTO");
    }

    @Test
    void rejectsMediaOwnedByAnotherContributor() {
        UUID user = UUID.randomUUID(), other = UUID.randomUUID(), district = UUID.randomUUID(), mediaId = UUID.randomUUID();
        SubmissionWrite body = write("PHOTO", district, null, mediaId, true, true);
        allowCategoryAndLanguage(body);
        when(repository.districtAvailable(district)).thenReturn(true);
        when(repository.media(mediaId, null)).thenReturn(new MediaAttachment(mediaId, other, "COMMUNITY_PHOTO", "PRIVATE", false));

        ApiException error = assertThrows(ApiException.class, () -> service.submit(user, body));

        assertEquals(HttpStatus.NOT_FOUND, error.status());
        verify(repository, never()).create(any(), any(), anyString());
    }

    @Test
    void requiresBothRightsAndConsentDeclarations() {
        UUID user = UUID.randomUUID(), district = UUID.randomUUID();
        ApiException error = assertThrows(ApiException.class, () -> service.submit(user, write("STORY", district, null, null, false, true)));
        assertEquals("INVALID_COMMUNITY_SUBMISSION", error.code());
        verifyNoInteractions(repository);
    }

    @Test
    void locationMustBelongToSelectedPublishedDistrict() {
        UUID user = UUID.randomUUID(), district = UUID.randomUUID(), location = UUID.randomUUID();
        when(repository.districtAvailable(district)).thenReturn(true);
        when(repository.locationAvailable(district, location)).thenReturn(false);

        ApiException error = assertThrows(ApiException.class, () -> service.submit(user, write("PLACE", district, location, null, true, true)));

        assertEquals(HttpStatus.BAD_REQUEST, error.status());
        verify(repository, never()).create(any(), any(), anyString());
    }

    @Test
    void pendingSubmissionIsNotAvailableFromPublicDetail() {
        UUID id = UUID.randomUUID();
        when(repository.publicItem(id, null)).thenReturn(null);
        ApiException error = assertThrows(ApiException.class, () -> service.publicItem(id));
        assertEquals(HttpStatus.NOT_FOUND, error.status());
    }

    @Test
    void contributorCannotReadAnotherUsersSubmission() {
        UUID id = UUID.randomUUID(), user = UUID.randomUUID();
        when(repository.ownedDetail(id, user)).thenReturn(null);
        ApiException error = assertThrows(ApiException.class, () -> service.mySubmission(id, user));
        assertEquals(HttpStatus.NOT_FOUND, error.status());
    }

    @Test
    void onlyChangesRequestedSubmissionsCanBeResubmitted() {
        UUID id = UUID.randomUUID(), user = UUID.randomUUID(), district = UUID.randomUUID();
        when(repository.ownedForUpdate(id, user)).thenReturn(new SubmissionRecord(id, user, "PENDING", false, null));
        ApiException error = assertThrows(ApiException.class, () -> service.resubmit(id, user, write("STORY", district, null, null, true, true)));
        assertEquals(HttpStatus.CONFLICT, error.status());
        verify(repository, never()).resubmit(any(), any(), anyString());
    }

    @Test
    void resubmissionReturnsChangesRequestedItemToPending() {
        UUID id = UUID.randomUUID(), user = UUID.randomUUID(), district = UUID.randomUUID();
        SubmissionWrite body = write("STORY", district, null, null, true, true);
        allowCategoryAndLanguage(body);
        when(repository.ownedForUpdate(id, user)).thenReturn(new SubmissionRecord(id, user, "CHANGES_REQUESTED", false, null));
        when(repository.districtAvailable(district)).thenReturn(true);
        when(repository.resubmit(id, body, "TEXT")).thenReturn(1);
        when(repository.detail(id)).thenReturn(detail(id, user, "PENDING", false));

        SubmissionDetail result = service.resubmit(id, user, body);

        assertEquals("PENDING", result.submission().status());
        verify(repository).addHistory(id, user, "RESUBMITTED", "CHANGES_REQUESTED", "PENDING", null);
    }

    @Test
    void approvalPublishesAndRecordsModeratorAndHistory() {
        UUID id = UUID.randomUUID(), mediaId = UUID.randomUUID(), moderator = UUID.randomUUID();
        when(repository.forUpdate(id)).thenReturn(new SubmissionRecord(id, UUID.randomUUID(), "PENDING", false, mediaId));
        when(repository.setReviewState(id, "APPROVED", true)).thenReturn(1);
        when(repository.detail(id)).thenReturn(detail(id, UUID.randomUUID(), "APPROVED", true));

        SubmissionDetail result = service.approve(id, moderator, "Reviewed source and rights.");

        assertTrue(result.submission().published());
        verify(repository).setMediaPublication(mediaId, "PUBLIC");
        verify(repository).addHistory(id, moderator, "APPROVED", "PENDING", "APPROVED", "Reviewed source and rights.");
    }

    @Test
    void approvalRequiresAnAuditReason() {
        ApiException error = assertThrows(ApiException.class, () -> service.approve(UUID.randomUUID(), UUID.randomUUID(), " "));
        assertEquals(HttpStatus.BAD_REQUEST, error.status());
        verifyNoInteractions(repository);
    }

    @Test
    void rejectionAndChangesRequestsRequireFeedback() {
        UUID id = UUID.randomUUID(), actor = UUID.randomUUID();
        ApiException rejection = assertThrows(ApiException.class, () -> service.reject(id, actor, "  "));
        ApiException changes = assertThrows(ApiException.class, () -> service.requestChanges(id, actor, null));
        assertEquals(HttpStatus.BAD_REQUEST, rejection.status());
        assertEquals(HttpStatus.BAD_REQUEST, changes.status());
        verifyNoInteractions(repository);
    }

    @Test
    void rejectionAndChangesRequestedStatesAreAuditedAndKeepMediaPrivate() {
        UUID rejectedId = UUID.randomUUID(), changesId = UUID.randomUUID(), mediaId = UUID.randomUUID();
        UUID moderator = UUID.randomUUID();
        when(repository.forUpdate(rejectedId)).thenReturn(new SubmissionRecord(rejectedId, UUID.randomUUID(), "PENDING", false, mediaId));
        when(repository.setReviewState(rejectedId, "REJECTED", false)).thenReturn(1);
        when(repository.detail(rejectedId)).thenReturn(detail(rejectedId, UUID.randomUUID(), "REJECTED", false));
        when(repository.forUpdate(changesId)).thenReturn(new SubmissionRecord(changesId, UUID.randomUUID(), "PENDING", false, null));
        when(repository.setReviewState(changesId, "CHANGES_REQUESTED", false)).thenReturn(1);
        when(repository.detail(changesId)).thenReturn(detail(changesId, UUID.randomUUID(), "CHANGES_REQUESTED", false));

        assertEquals("REJECTED", service.reject(rejectedId, moderator, "Rights could not be confirmed.").submission().status());
        assertEquals("CHANGES_REQUESTED", service.requestChanges(changesId, moderator, "Please clarify the source.").submission().status());

        verify(repository).setMediaPublication(mediaId, "PRIVATE");
        verify(repository).addHistory(rejectedId, moderator, "REJECTED", "PENDING", "REJECTED", "Rights could not be confirmed.");
        verify(repository).addHistory(changesId, moderator, "CHANGES_REQUESTED", "PENDING", "CHANGES_REQUESTED", "Please clarify the source.");
    }

    @Test
    void cannotApplyAnActionToAnAlreadyReviewedSubmission() {
        UUID id = UUID.randomUUID(), actor = UUID.randomUUID();
        when(repository.forUpdate(id)).thenReturn(new SubmissionRecord(id, UUID.randomUUID(), "APPROVED", true, null));
        ApiException error = assertThrows(ApiException.class, () -> service.reject(id, actor, "Reason"));
        assertEquals(HttpStatus.CONFLICT, error.status());
        verify(repository, never()).setReviewState(any(), anyString(), anyBoolean());
    }

    @Test
    void unpublishKeepsApprovedStatusAndMakesMediaPrivate() {
        UUID id = UUID.randomUUID(), admin = UUID.randomUUID(), mediaId = UUID.randomUUID();
        when(repository.forUpdate(id)).thenReturn(new SubmissionRecord(id, UUID.randomUUID(), "APPROVED", true, mediaId));
        when(repository.setReviewState(id, "APPROVED", false)).thenReturn(1);
        when(repository.detail(id)).thenReturn(detail(id, UUID.randomUUID(), "APPROVED", false));

        SubmissionDetail result = service.unpublish(id, admin, "Privacy request.");

        assertEquals("APPROVED", result.submission().status());
        assertFalse(result.submission().published());
        verify(repository).setMediaPublication(mediaId, "PRIVATE");
        verify(repository).addHistory(id, admin, "UNPUBLISHED", "APPROVED", "APPROVED", "Privacy request.");
    }

    @Test
    void republishRequiresApprovedUnpublishedContentAndRecordsTheAction() {
        UUID id = UUID.randomUUID(), admin = UUID.randomUUID(), mediaId = UUID.randomUUID();
        when(repository.forUpdate(id)).thenReturn(new SubmissionRecord(id, UUID.randomUUID(), "APPROVED", false, mediaId));
        when(repository.setReviewState(id, "APPROVED", true)).thenReturn(1);
        when(repository.detail(id)).thenReturn(detail(id, UUID.randomUUID(), "APPROVED", true));

        SubmissionDetail result = service.publish(id, admin, "Contributor confirmed permission.");

        assertTrue(result.submission().published());
        verify(repository).setMediaPublication(mediaId, "PUBLIC");
        verify(repository).addHistory(id, admin, "REPUBLISHED", "APPROVED", "APPROVED", "Contributor confirmed permission.");
    }

    @Test
    void galleryAcceptsSupportedFiltersAndPassesPaginationToRepository() {
        PageResponse<GalleryItem> expected = new PageResponse<>(List.of(), 2, 6, 0, 0);
        when(repository.gallery("stories-and-language", "VIDEO", null, 2, 6)).thenReturn(expected);

        PageResponse<GalleryItem> result = service.gallery("Stories-and-Language", "video", 2, 6);

        assertSame(expected, result);
        verify(repository).gallery("stories-and-language", "VIDEO", null, 2, 6);
    }

    @Test
    void rejectsInvalidPaginationAndFilterValuesBeforeRepositoryQuery() {
        assertThrows(ApiException.class, () -> service.gallery("DROP TABLE", null, 0, 12));
        assertThrows(ApiException.class, () -> service.gallery(null, "TEXT", 0, 12));
        assertThrows(ApiException.class, () -> service.gallery(null, null, -1, 12));
        verifyNoInteractions(repository);
    }

    private static SubmissionWrite write(String type, UUID district, UUID location, UUID media,
            boolean rights, boolean consent) {
        return new SubmissionWrite("A contributor note", "A community description.", type, district, location, media,
                "Contributor source", "https://example.org/source", rights, consent, UUID.randomUUID(),
                "STORY".equals(type) ? UUID.randomUUID() : null, null, null, null);
    }

    private void allowCategoryAndLanguage(SubmissionWrite body) {
        when(repository.category(body.categoryId())).thenReturn(new CommunityCategory(body.categoryId(), "community-category", "Community category", "", 0, true));
        if (body.storyLanguageId() != null) when(repository.languageAvailable(body.storyLanguageId())).thenReturn(true);
    }

    private static SubmissionDetail detail(UUID id, UUID user, String status, boolean published) {
        OffsetDateTime now = OffsetDateTime.now();
        SubmissionSummary summary = new SubmissionSummary(id, user, "contributor", UUID.randomUUID(), "Community category",
                "A contribution", "STORY", "TEXT", UUID.randomUUID(), "district", "District", null, null, null, null, null, status, published,
                now, now, published ? now : null, null, "Description");
        return new SubmissionDetail(summary, "Description", null, null, true, true, null, null, null, null, null, null, List.of());
    }
}
