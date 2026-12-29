package com.pahadika.api.admin;

import static com.pahadika.api.admin.AdminDeskDtos.*;

import com.pahadika.api.media.MediaService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
public class AdminDeskController {
    private final AdminDeskService desk;
    private final MediaService media;
    public AdminDeskController(AdminDeskService desk, MediaService media) { this.desk = desk; this.media = media; }

    @GetMapping("/community/managed-gallery")
    public List<GalleryItem> publicGallery(@RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String mediaType) { return desk.publicGallery(categoryId, mediaType); }
    @GetMapping("/community/managed-gallery/{id}")
    public GalleryItem publicGalleryItem(@PathVariable UUID id) { return desk.publicGalleryItem(id); }
    @GetMapping("/admin/gallery/categories")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public List<GalleryCategory> galleryCategories() { return desk.galleryCategories(); }
    @GetMapping("/admin/gallery")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public List<GalleryItem> gallery() { return desk.adminGallery(); }
    @PostMapping("/admin/gallery")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public ResponseEntity<GalleryItem> createGalleryItem(@Valid @RequestBody GalleryWrite body, JwtAuthenticationToken principal) {
        GalleryItem saved = desk.saveGallery(null, body, actor(principal));
        return ResponseEntity.created(URI.create("/api/v1/admin/gallery/" + saved.id())).body(saved);
    }
    @PutMapping("/admin/gallery/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public GalleryItem updateGalleryItem(@PathVariable UUID id, @Valid @RequestBody GalleryWrite body, JwtAuthenticationToken principal) {
        return desk.saveGallery(id, body, actor(principal));
    }
    @DeleteMapping("/admin/gallery/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public ResponseEntity<Void> deactivateGalleryItem(@PathVariable UUID id) { desk.deactivateGallery(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/festivals")
    public List<Festival> publicFestivals() { return desk.festivals(true); }
    @GetMapping("/festivals/{slug}")
    public Festival publicFestival(@PathVariable String slug) { return desk.festival(slug, true); }
    @GetMapping("/admin/festivals")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public List<Festival> festivals() { return desk.festivals(false); }
    @PostMapping("/admin/festivals")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public ResponseEntity<Festival> createFestival(@Valid @RequestBody FestivalWrite body, JwtAuthenticationToken principal) {
        Festival saved = desk.saveFestival(null, body, actor(principal));
        return ResponseEntity.status(HttpStatus.CREATED).location(URI.create("/api/v1/admin/festivals/" + saved.id())).body(saved);
    }
    @PutMapping("/admin/festivals/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public Festival updateFestival(@PathVariable UUID id, @Valid @RequestBody FestivalWrite body, JwtAuthenticationToken principal) {
        return desk.saveFestival(id, body, actor(principal));
    }
    @DeleteMapping("/admin/festivals/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public ResponseEntity<Void> deactivateFestival(@PathVariable UUID id) { desk.deactivateFestival(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/news")
    public List<NewsItem> publicNews() { return desk.news(true); }
    @GetMapping("/news/{slug}")
    public NewsItem publicNewsItem(@PathVariable String slug) { return desk.newsItem(slug, true); }
    @GetMapping("/admin/news")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public List<NewsItem> news() { return desk.news(false); }
    @PostMapping("/admin/news")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public ResponseEntity<NewsItem> createNews(@Valid @RequestBody NewsWrite body, JwtAuthenticationToken principal) {
        NewsItem saved = desk.saveNews(null, body, actor(principal));
        return ResponseEntity.status(HttpStatus.CREATED).location(URI.create("/api/v1/admin/news/" + saved.id())).body(saved);
    }
    @PutMapping("/admin/news/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public NewsItem updateNews(@PathVariable UUID id, @Valid @RequestBody NewsWrite body, JwtAuthenticationToken principal) {
        return desk.saveNews(id, body, actor(principal));
    }
    @DeleteMapping("/admin/news/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public ResponseEntity<Void> deactivateNews(@PathVariable UUID id) { desk.deactivateNews(id); return ResponseEntity.noContent().build(); }

    @GetMapping("/quizzes/categories")
    public List<QuizCategory> publicQuizCategories() { return desk.quizCategories(); }
    @GetMapping("/admin/quizzes/categories")
    @PreAuthorize("@permissionAuthorizationService.has('quiz.manage')")
    public List<QuizCategory> quizCategories() { return desk.quizCategories(); }
    @GetMapping("/quizzes")
    public List<PublicQuizQuestion> publicQuizQuestions(@RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String difficulty) { return desk.publicQuizQuestions(categoryId, difficulty); }
    @PostMapping("/quizzes/sessions")
    public QuizSessionStart startQuiz(@Valid @RequestBody QuizStartRequest body, Authentication authentication) {
        return desk.startQuiz(body, optionalActor(authentication));
    }
    @PostMapping("/quizzes/attempts")
    public QuizAttemptResult submitQuiz(@Valid @RequestBody QuizAttemptWrite body, Authentication authentication) {
        return desk.submitQuiz(body, optionalActor(authentication));
    }
    @GetMapping("/admin/quizzes")
    @PreAuthorize("@permissionAuthorizationService.has('quiz.manage')")
    public List<QuizQuestion> quizQuestions() { return desk.quizQuestions(false); }
    @PostMapping("/admin/quizzes/batch")
    @PreAuthorize("@permissionAuthorizationService.has('quiz.manage')")
    public List<QuizQuestion> createQuizQuestions(@Valid @RequestBody QuizBatchWrite body) { return desk.saveQuizBatch(body); }
    @PutMapping("/admin/quizzes/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('quiz.manage')")
    public QuizQuestion updateQuizQuestion(@PathVariable UUID id, @Valid @RequestBody QuizQuestionWrite body) { return desk.saveQuizQuestion(id, body); }
    @DeleteMapping("/admin/quizzes/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('quiz.manage')")
    public ResponseEntity<Void> deactivateQuizQuestion(@PathVariable UUID id) { desk.deactivateQuestion(id); return ResponseEntity.noContent().build(); }

    @PostMapping(path = "/media/admin-video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@permissionAuthorizationService.has('content.manage')")
    public ResponseEntity<?> uploadAdminVideo(JwtAuthenticationToken principal, @RequestPart("file") MultipartFile file) {
        UUID id = media.uploadLocationVideo(actor(principal), file);
        return ResponseEntity.created(URI.create("/api/v1/media/" + id))
                .body(java.util.Map.of("id", id, "url", "/api/v1/media/" + id, "mediaType", "VIDEO", "publicationState", "PRIVATE"));
    }

    private static UUID actor(JwtAuthenticationToken principal) { return UUID.fromString(principal.getToken().getSubject()); }
    private static UUID optionalActor(Authentication authentication) {
        return authentication instanceof JwtAuthenticationToken token ? actor(token) : null;
    }
}
