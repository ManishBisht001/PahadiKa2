package com.pahadika.api.community;

import static com.pahadika.api.community.CommunityDtos.*;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/community")
public class CommunityController {
    private final CommunityService community;
    private final CommunityEngagementService engagement;
    public CommunityController(CommunityService community, CommunityEngagementService engagement) {
        this.community = community; this.engagement = engagement;
    }

    @GetMapping("/categories")
    public java.util.List<CommunityCategory> categories() { return community.categories(false); }

    @GetMapping("/gallery")
    public PageResponse<GalleryItem> gallery(@RequestParam(required = false) String category,
            @RequestParam(required = false) String mediaType, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size, Authentication authentication) {
        return community.gallery(category, mediaType, optionalActor(authentication), page, size);
    }

    @GetMapping("/gallery/{id}")
    public GalleryItem galleryItem(@PathVariable UUID id, Authentication authentication) { return community.publicItem(id, optionalActor(authentication)); }

    @GetMapping("/gallery/{id}/engagement")
    public Engagement engagement(@PathVariable UUID id, Authentication authentication) {
        return engagement.engagement(id, optionalActor(authentication));
    }

    @PutMapping("/gallery/{id}/like")
    public Engagement like(@PathVariable UUID id, JwtAuthenticationToken principal) {
        return engagement.like(id, actor(principal), true);
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/gallery/{id}/like")
    public Engagement unlike(@PathVariable UUID id, JwtAuthenticationToken principal) {
        return engagement.like(id, actor(principal), false);
    }

    @PutMapping("/gallery/{id}/watchlist")
    public Engagement save(@PathVariable UUID id, JwtAuthenticationToken principal) {
        return engagement.save(id, actor(principal), true);
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/gallery/{id}/watchlist")
    public Engagement unsave(@PathVariable UUID id, JwtAuthenticationToken principal) {
        return engagement.save(id, actor(principal), false);
    }

    @GetMapping("/watchlist")
    public PageResponse<GalleryItem> watchlist(JwtAuthenticationToken principal,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return engagement.watchlist(actor(principal), page, size);
    }

    @GetMapping("/places/{placeSlug}/experiences")
    public PageResponse<GalleryItem> experiences(@PathVariable String placeSlug,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "6") int size,
            @RequestParam(defaultValue = "LATEST") String sort, Authentication authentication) {
        return community.placeExperiences(placeSlug, sort, optionalActor(authentication), page, size);
    }

    @GetMapping("/experiences/{id}/useful")
    public UsefulEngagement useful(@PathVariable UUID id, Authentication authentication) {
        return engagement.useful(id, optionalActor(authentication));
    }

    @PutMapping("/experiences/{id}/useful")
    public UsefulEngagement useful(@PathVariable UUID id, JwtAuthenticationToken principal) {
        return engagement.setUseful(id, actor(principal), true);
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/experiences/{id}/useful")
    public UsefulEngagement removeUseful(@PathVariable UUID id, JwtAuthenticationToken principal) {
        return engagement.setUseful(id, actor(principal), false);
    }

    @GetMapping("/stories")
    public PageResponse<CommunityStory> stories(@RequestParam(required = false) String language,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return community.publicStories(language, page, size);
    }

    @GetMapping("/stories/{id}")
    public CommunityStory story(@PathVariable UUID id) { return community.publicStory(id); }

    @PostMapping("/submissions")
    public ResponseEntity<SubmissionDetail> submit(@Valid @RequestBody SubmissionWrite body, JwtAuthenticationToken principal) {
        SubmissionDetail created = community.submit(actor(principal), body);
        return ResponseEntity.created(URI.create("/api/v1/community/submissions/" + created.submission().id())).body(created);
    }

    @GetMapping("/submissions/mine")
    public PageResponse<SubmissionSummary> mine(JwtAuthenticationToken principal,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "APPROVED") String status) {
        return community.mySubmissions(actor(principal), status, page, size);
    }

    @GetMapping("/submissions/{id}")
    public SubmissionDetail mySubmission(@PathVariable UUID id, JwtAuthenticationToken principal) {
        return community.mySubmission(id, actor(principal));
    }

    @PutMapping("/submissions/{id}")
    public SubmissionDetail resubmit(@PathVariable UUID id, @Valid @RequestBody SubmissionWrite body,
            JwtAuthenticationToken principal) {
        return community.resubmit(id, actor(principal), body);
    }

    private static UUID actor(JwtAuthenticationToken principal) { return UUID.fromString(principal.getToken().getSubject()); }
    private static UUID optionalActor(Authentication authentication) {
        return authentication instanceof JwtAuthenticationToken token ? actor(token) : null;
    }
}
