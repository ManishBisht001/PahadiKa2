package com.pahadika.api.media;

import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.access.prepost.PreAuthorize;
import com.pahadika.api.security.PermissionAuthorizationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/media")
public class MediaController {
    private final MediaService media;
    private final PermissionAuthorizationService permissions;
    public MediaController(MediaService media, PermissionAuthorizationService permissions) {
        this.media = media; this.permissions = permissions;
    }

    @PostMapping(path = "/profile-photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> upload(JwtAuthenticationToken principal, @RequestPart("file") MultipartFile file) {
        UUID id = media.uploadProfileImage(UUID.fromString(principal.getToken().getSubject()), file);
        return ResponseEntity.created(java.net.URI.create("/api/v1/media/" + id)).body(java.util.Map.of("id", id, "url", "/media/" + id));
    }

    @PostMapping(path = "/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public ResponseEntity<?> uploadContentPhoto(JwtAuthenticationToken principal, @RequestPart("file") MultipartFile file) {
        UUID id = media.uploadPhoto(UUID.fromString(principal.getToken().getSubject()), file);
        return ResponseEntity.created(java.net.URI.create("/api/v1/media/" + id)).body(java.util.Map.of("id", id, "url", "/media/" + id, "publicationState", "PRIVATE"));
    }

    @PostMapping(path = "/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@permissionAuthorizationService.has('culture.manage')")
    public ResponseEntity<?> uploadLessonAudio(JwtAuthenticationToken principal, @RequestPart("file") MultipartFile file) {
        UUID id = media.uploadLessonAudio(UUID.fromString(principal.getToken().getSubject()), file);
        return ResponseEntity.created(java.net.URI.create("/api/v1/media/" + id)).body(java.util.Map.of("id", id, "url", "/api/v1/media/" + id, "publicationState", "PRIVATE"));
    }

    @PostMapping(path = "/community", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadCommunityMedia(JwtAuthenticationToken principal, @RequestPart("file") MultipartFile file) {
        MediaService.UploadedCommunityMedia uploaded = media.uploadCommunityMedia(UUID.fromString(principal.getToken().getSubject()), file);
        return ResponseEntity.created(java.net.URI.create("/api/v1/media/" + uploaded.id()))
                .body(java.util.Map.of("id", uploaded.id(), "mediaType", uploaded.mediaType(), "publicationState", "PRIVATE"));
    }

    @PostMapping(path = "/place-video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@permissionAuthorizationService.has('locations.manage')")
    public ResponseEntity<?> uploadPlaceVideo(JwtAuthenticationToken principal, @RequestPart("file") MultipartFile file) {
        UUID id = media.uploadLocationVideo(UUID.fromString(principal.getToken().getSubject()), file);
        return ResponseEntity.created(java.net.URI.create("/api/v1/media/" + id))
                .body(java.util.Map.of("id", id, "mediaType", "VIDEO", "publicationState", "PRIVATE"));
    }

    @PostMapping(path = "/community-audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadCommunityStoryAudio(JwtAuthenticationToken principal, @RequestPart("file") MultipartFile file) {
        UUID id = media.uploadCommunityStoryAudio(UUID.fromString(principal.getToken().getSubject()), file);
        return ResponseEntity.created(java.net.URI.create("/api/v1/media/" + id))
                .body(java.util.Map.of("id", id, "mediaType", "AUDIO", "publicationState", "PRIVATE"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> read(@PathVariable UUID id, org.springframework.security.core.Authentication authentication) {
        UUID viewer = authentication instanceof JwtAuthenticationToken token ? UUID.fromString(token.getToken().getSubject()) : null;
        boolean canReview = authentication instanceof JwtAuthenticationToken
                && (permissions.has("content.moderate") || permissions.has("content.manage"));
        boolean canPreviewCultureTopics = authentication instanceof JwtAuthenticationToken
                && permissions.has("culture.manage");
        MediaService.MediaContent content = media.read(id, viewer, canReview, canPreviewCultureTopics);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(content.mimeType()))
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(content.publicAsset() ? CacheControl.noCache() : CacheControl.noStore())
                .body(content.bytes());
    }
}
