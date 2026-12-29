package com.pahadika.api.community;

import static com.pahadika.api.community.CommunityDtos.*;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.community.CommunityRepository.MediaAttachment;
import java.net.URI;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommunityService {
    private static final Set<String> CONTRIBUTION_TYPES = Set.of(
            "PHOTO", "VIDEO", "STORY", "TRADITION", "FESTIVAL", "FOOD", "PLACE", "HERITAGE", "OTHER", "EXPERIENCE");
    private static final Set<String> MEDIA_TYPES = Set.of("TEXT", "PHOTO", "VIDEO", "AUDIO");
    private static final Set<String> STATUSES = Set.of("PENDING", "APPROVED", "REJECTED", "CHANGES_REQUESTED");
    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");
    private final CommunityRepository repository;

    public CommunityService(CommunityRepository repository) { this.repository = repository; }

    public PageResponse<GalleryItem> gallery(String category, String mediaType, int page, int size) {
        return gallery(category, mediaType, null, page, size);
    }

    public PageResponse<GalleryItem> gallery(String category, String mediaType, UUID viewerId, int page, int size) {
        validatePage(page, size);
        return repository.gallery(checkedSlug(category), checkedChoice(mediaType, Set.of("PHOTO", "VIDEO")), viewerId, page, size);
    }

    public PageResponse<GalleryItem> placeExperiences(String locationSlug, int page, int size) {
        return placeExperiences(locationSlug, "LATEST", null, page, size);
    }

    public PageResponse<GalleryItem> placeExperiences(String locationSlug, String sort, UUID viewerId, int page, int size) {
        validatePage(page, size);
        String slug = checkedSlug(locationSlug);
        if (slug == null) throw invalid("Choose an existing place.");
        String order = checkedChoice(sort, Set.of("LATEST", "MOST_USEFUL"));
        return repository.placeExperiences(slug, order == null ? "LATEST" : order, viewerId, page, size);
    }

    public List<CommunityCategory> categories(boolean includeInactive) { return repository.categories(includeInactive); }

    @Transactional
    public CommunityCategory saveCategory(UUID id, CommunityCategoryWrite body) {
        if (body == null || body.name() == null || body.name().isBlank() || body.name().trim().length() > 140
                || body.displayOrder() == null || body.displayOrder() < 0 || body.displayOrder() > 100_000) {
            throw invalid("Enter a category name and a valid display order.");
        }
        if (id != null && repository.category(id) == null) throw notFound();
        String base = slugify(body.name());
        String slug = base;
        for (int suffix = 2; repository.categorySlugInUse(slug, id); suffix++) {
            String end = "-" + suffix;
            slug = base.substring(0, Math.min(base.length(), 100 - end.length())) + end;
        }
        return repository.saveCategory(id, slug, body);
    }

    @Transactional
    public void deactivateCategory(UUID id) {
        if (repository.category(id) == null) throw notFound();
        repository.deactivateCategory(id);
    }

    public PageResponse<CommunityStory> publicStories(String languageSlug, int page, int size) {
        validatePage(page, size);
        return repository.publicStories(checkedSlug(languageSlug), page, size);
    }

    public CommunityStory publicStory(UUID id) {
        CommunityStory story = repository.publicStory(id);
        if (story == null) throw notFound();
        return story;
    }

    public GalleryItem publicItem(UUID id) {
        return publicItem(id, null);
    }

    public GalleryItem publicItem(UUID id, UUID viewerId) {
        GalleryItem item = repository.publicItem(id, viewerId);
        if (item == null) throw notFound();
        return item;
    }

    public boolean publicExperience(UUID id) { return repository.publicExperience(id); }

    @Transactional
    public SubmissionDetail submit(UUID ownerId, SubmissionWrite body) {
        validateBody(body);
        String mediaType = validateAndGetMediaType(ownerId, body, null);
        validateCoverMedia(ownerId, body.coverMediaId(), null);
        UUID id = repository.create(ownerId, body, mediaType);
        repository.addHistory(id, ownerId, "SUBMITTED", null, "PENDING", null);
        return requiredDetail(id);
    }

    public PageResponse<SubmissionSummary> mySubmissions(UUID ownerId, int page, int size) {
        return mySubmissions(ownerId, "APPROVED", page, size);
    }

    public PageResponse<SubmissionSummary> mySubmissions(UUID ownerId, String status, int page, int size) {
        validatePage(page, size);
        String filter = checkedChoice(status, Set.of("APPROVED", "PENDING", "NEEDS_ATTENTION", "ALL"));
        return repository.mySubmissions(ownerId, filter == null ? "APPROVED" : filter, page, size);
    }

    public SubmissionDetail mySubmission(UUID id, UUID ownerId) {
        SubmissionDetail detail = repository.ownedDetail(id, ownerId);
        if (detail == null) throw notFound();
        return detail;
    }

    @Transactional
    public SubmissionDetail resubmit(UUID id, UUID ownerId, SubmissionWrite body) {
        SubmissionRecord current = repository.ownedForUpdate(id, ownerId);
        if (current == null) throw notFound();
        if (!"CHANGES_REQUESTED".equals(current.status())) throw transitionError();
        validateBody(body);
        String mediaType = validateAndGetMediaType(ownerId, body, id);
        validateCoverMedia(ownerId, body.coverMediaId(), id);
        if (repository.resubmit(id, body, mediaType) != 1) throw transitionError();
        repository.addHistory(id, ownerId, "RESUBMITTED", "CHANGES_REQUESTED", "PENDING", null);
        return requiredDetail(id);
    }

    public PageResponse<SubmissionSummary> reviewQueue(String status, String district, String category,
            String mediaType, int page, int size) {
        validatePage(page, size);
        String cleanStatus = checkedChoice(status, STATUSES);
        return repository.reviewQueue(cleanStatus, checkedSlug(district), checkedSlug(category),
                checkedChoice(mediaType, MEDIA_TYPES), page, size);
    }

    public SubmissionDetail adminSubmission(UUID id) { return requiredDetail(id); }

    @Transactional
    public SubmissionDetail editByModerator(UUID id, UUID moderatorId, SubmissionWrite body) {
        SubmissionRecord current = repository.forUpdate(id);
        if (current == null) throw notFound();
        SubmissionDetail existing = requiredDetail(id);
        validateBody(body);
        if (!java.util.Objects.equals(body.mediaId(), current.mediaId())
                || !java.util.Objects.equals(body.coverMediaId(), existing.coverMediaId())
                || !java.util.Objects.equals(body.contributionType(), existing.submission().contributionType())
                || !java.util.Objects.equals(body.districtId(), existing.submission().districtId())
                || !java.util.Objects.equals(body.locationId(), existing.submission().locationId())) {
            throw invalid("Moderators can edit story and contribution details while keeping the submitted media attached.");
        }
        if (repository.editByModerator(id, body) != 1) throw transitionError();
        repository.setMediaPublication(current.mediaId(), "PRIVATE");
        repository.setCoverMediaPublication(existing.coverMediaId(), "PRIVATE");
        repository.addHistory(id, moderatorId, "MODERATOR_EDITED", current.status(), "PENDING", "Edited by a moderator; returned to review.");
        return requiredDetail(id);
    }

    @Transactional
    public SubmissionDetail approve(UUID id, UUID moderatorId, String reason) {
        return review(id, moderatorId, "APPROVED", "APPROVED", cleanReason(reason, true));
    }

    @Transactional
    public SubmissionDetail reject(UUID id, UUID moderatorId, String reason) {
        return review(id, moderatorId, "REJECTED", "REJECTED", cleanReason(reason, true));
    }

    @Transactional
    public SubmissionDetail requestChanges(UUID id, UUID moderatorId, String reason) {
        return review(id, moderatorId, "CHANGES_REQUESTED", "CHANGES_REQUESTED", cleanReason(reason, true));
    }

    @Transactional
    private SubmissionDetail review(UUID id, UUID moderatorId, String status, String action, String reason) {
        SubmissionRecord current = repository.forUpdate(id);
        if (current == null) throw notFound();
        if (!"PENDING".equals(current.status())) throw transitionError();
        boolean publish = "APPROVED".equals(status);
        if (repository.setReviewState(id, status, publish) != 1) throw transitionError();
        repository.setMediaPublication(current.mediaId(), publish ? "PUBLIC" : "PRIVATE");
        SubmissionDetail existing = repository.detail(id);
        repository.setCoverMediaPublication(existing == null ? null : existing.coverMediaId(), publish ? "PUBLIC" : "PRIVATE");
        repository.addHistory(id, moderatorId, action, current.status(), status, reason);
        return requiredDetail(id);
    }

    @Transactional
    public SubmissionDetail unpublish(UUID id, UUID administratorId, String reason) {
        SubmissionRecord current = repository.forUpdate(id);
        if (current == null) throw notFound();
        if (!"APPROVED".equals(current.status()) || !current.published()) throw transitionError();
        String normalizedReason = cleanReason(reason, true);
        if (repository.setReviewState(id, "APPROVED", false) != 1) throw transitionError();
        repository.setMediaPublication(current.mediaId(), "PRIVATE");
        SubmissionDetail existing = repository.detail(id);
        repository.setCoverMediaPublication(existing == null ? null : existing.coverMediaId(), "PRIVATE");
        repository.addHistory(id, administratorId, "UNPUBLISHED", "APPROVED", "APPROVED", normalizedReason);
        return requiredDetail(id);
    }

    @Transactional
    public SubmissionDetail publish(UUID id, UUID administratorId, String reason) {
        SubmissionRecord current = repository.forUpdate(id);
        if (current == null) throw notFound();
        if (!"APPROVED".equals(current.status()) || current.published()) throw transitionError();
        String normalizedReason = cleanReason(reason, true);
        if (repository.setReviewState(id, "APPROVED", true) != 1) throw transitionError();
        repository.setMediaPublication(current.mediaId(), "PUBLIC");
        SubmissionDetail existing = repository.detail(id);
        repository.setCoverMediaPublication(existing == null ? null : existing.coverMediaId(), "PUBLIC");
        repository.addHistory(id, administratorId, "REPUBLISHED", "APPROVED", "APPROVED", normalizedReason);
        return requiredDetail(id);
    }

    private String validateAndGetMediaType(UUID ownerId, SubmissionWrite body, UUID excludingSubmissionId) {
        if (body.mediaId() == null) {
            if ("PHOTO".equals(body.contributionType()) || "VIDEO".equals(body.contributionType())) {
                throw invalid("Photo and video contributions need a validated media upload.");
            }
            return "TEXT";
        }
        MediaAttachment media = repository.media(body.mediaId(), excludingSubmissionId);
        if (media == null || media.ownerId() == null || !ownerId.equals(media.ownerId()) || media.inUse()
                || !"PRIVATE".equals(media.publicationState())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "The uploaded community media could not be attached.");
        }
        String type = switch (media.mediaKind()) {
            case "COMMUNITY_PHOTO" -> "PHOTO";
            case "COMMUNITY_VIDEO" -> "VIDEO";
            case "COMMUNITY_AUDIO" -> "AUDIO";
            default -> throw invalid("Choose a photo or video uploaded for this community submission.");
        };
        if ("PHOTO".equals(body.contributionType()) && !"PHOTO".equals(type)) throw invalid("A photo contribution needs a photo upload.");
        if ("VIDEO".equals(body.contributionType()) && !"VIDEO".equals(type)) throw invalid("A video contribution needs a video upload.");
        if ("STORY".equals(body.contributionType()) && !"AUDIO".equals(type)) throw invalid("A regional story can only attach an audio recording.");
        if (!"STORY".equals(body.contributionType()) && "AUDIO".equals(type)) throw invalid("Audio recordings can only be attached to regional stories.");
        return type;
    }

    private void validateBody(SubmissionWrite body) {
        if (body == null || body.title() == null || body.title().isBlank() || body.title().trim().length() > 180
                || body.description() == null || body.description().isBlank() || body.description().trim().length() > 12000) {
            throw invalid("Enter a title and description within the allowed limits.");
        }
        if (!CONTRIBUTION_TYPES.contains(body.contributionType())) throw invalid("Choose a supported contribution type.");
        if (!Boolean.TRUE.equals(body.rightsDeclared()) || !Boolean.TRUE.equals(body.consentConfirmed())) {
            throw invalid("Confirm the content rights declaration and community review consent.");
        }
        if (body.districtId() != null && !repository.districtAvailable(body.districtId())) {
            throw invalid("Choose an active published district.");
        }
        if (body.locationId() != null && (body.districtId() == null || !repository.locationAvailable(body.districtId(), body.locationId()))) {
            throw invalid("Choose a published location in the selected district.");
        }
        if ("EXPERIENCE".equals(body.contributionType()) && body.locationId() == null) throw invalid("Choose the existing place this experience is about.");
        if (body.categoryId() == null || repository.category(body.categoryId()) == null || !repository.category(body.categoryId()).active()) {
            throw invalid("Choose an active community category.");
        }
        if ("STORY".equals(body.contributionType())) {
            if (body.storyLanguageId() == null || !repository.languageAvailable(body.storyLanguageId())) throw invalid("Choose a published regional language for this story.");
        } else if (body.storyLanguageId() != null || body.hindiTranslation() != null || body.englishTranslation() != null) {
            throw invalid("Language and translation fields are only for regional stories.");
        }
        if (body.sourceName() != null && body.sourceName().trim().length() > 180) throw invalid("Source name is too long.");
        if (body.sourceUrl() != null && !body.sourceUrl().isBlank()) {
            if (body.sourceUrl().trim().length() > 800 || !safeHttpUrl(body.sourceUrl().trim())) throw invalid("Enter a valid HTTP or HTTPS source URL.");
        }
    }

    private static boolean safeHttpUrl(String value) {
        try {
            URI uri = URI.create(value);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (IllegalArgumentException exception) { return false; }
    }

    private static String cleanReason(String reason, boolean required) {
        String clean = reason == null ? "" : reason.trim();
        if (required && clean.isEmpty()) throw invalid("A reason is required for this moderation action.");
        if (clean.length() > 2000) throw invalid("The moderation reason is too long.");
        return clean.isEmpty() ? null : clean;
    }

    private SubmissionDetail requiredDetail(UUID id) {
        SubmissionDetail detail = repository.detail(id);
        if (detail == null) throw notFound();
        return detail;
    }

    private static String checkedChoice(String value, Set<String> allowed) {
        if (value == null || value.isBlank()) return null;
        String candidate = value.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(candidate)) throw invalid("A filter value is not supported.");
        return candidate;
    }

    private static String checkedSlug(String value) {
        if (value == null || value.isBlank()) return null;
        String candidate = value.trim().toLowerCase(Locale.ROOT);
        if (!SLUG.matcher(candidate).matches() || candidate.length() > 120) throw invalid("A location filter is not valid.");
        return candidate;
    }

    private void validateCoverMedia(UUID ownerId, UUID mediaId, UUID excludingSubmissionId) {
        if (mediaId == null) return;
        MediaAttachment media = repository.media(mediaId, excludingSubmissionId);
        if (media == null || !ownerId.equals(media.ownerId()) || media.inUse() || !"PRIVATE".equals(media.publicationState())
                || !"COMMUNITY_PHOTO".equals(media.mediaKind())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEDIA_NOT_FOUND", "The uploaded community cover could not be attached.");
        }
    }

    private static String slugify(String value) {
        String result = Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return result.isBlank() ? "category" : result.substring(0, Math.min(100, result.length()));
    }

    private static void validatePage(int page, int size) {
        if (page < 0 || page > 100_000 || size < 1 || size > 50) throw invalid("Choose a page from 0 to 100000 and a page size from 1 to 50.");
    }

    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COMMUNITY_SUBMISSION", message); }
    private static ApiException notFound() { return new ApiException(HttpStatus.NOT_FOUND, "COMMUNITY_SUBMISSION_NOT_FOUND", "The requested community submission was not found."); }
    private static ApiException transitionError() { return new ApiException(HttpStatus.CONFLICT, "INVALID_MODERATION_TRANSITION", "The submission changed state and cannot accept this action."); }
}
