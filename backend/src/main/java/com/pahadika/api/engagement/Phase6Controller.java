package com.pahadika.api.engagement;

import static com.pahadika.api.engagement.Phase6Dtos.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class Phase6Controller {
    private final Phase6Service service;
    public Phase6Controller(Phase6Service service) { this.service = service; }

    @GetMapping("/search")
    public List<SearchResult> search(@RequestParam("q") String query) { return service.search(query); }

    @GetMapping("/wishlist")
    public List<WishlistItem> wishlist(JwtAuthenticationToken principal) { return service.wishlist(actor(principal)); }

    @GetMapping("/likes/{type}/{id}")
    public LikeStatus likeStatus(@PathVariable String type, @PathVariable UUID id, Authentication authentication) {
        return service.likeStatus(type, id, optionalActor(authentication));
    }
    @PutMapping("/likes/{type}/{id}")
    public LikeStatus like(@PathVariable String type, @PathVariable UUID id, JwtAuthenticationToken principal) {
        return service.setLike(actor(principal), type, id, true);
    }
    @DeleteMapping("/likes/{type}/{id}")
    public LikeStatus unlike(@PathVariable String type, @PathVariable UUID id, JwtAuthenticationToken principal) {
        return service.setLike(actor(principal), type, id, false);
    }
    @PutMapping("/wishlist/{type}/{id}")
    public ResponseEntity<Void> saveWishlist(@PathVariable String type, @PathVariable UUID id, JwtAuthenticationToken principal) {
        service.saveWishlist(actor(principal), type, id); return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/wishlist/{type}/{id}")
    public ResponseEntity<Void> removeWishlist(@PathVariable String type, @PathVariable UUID id, JwtAuthenticationToken principal) {
        service.removeWishlist(actor(principal), type, id); return ResponseEntity.noContent().build();
    }

    @GetMapping("/users/me/activity")
    public ActivityOverview activity(JwtAuthenticationToken principal) { return service.activity(actor(principal)); }
    @GetMapping("/users/me/quiz-history")
    public QuizOverview quizHistory(JwtAuthenticationToken principal) { return service.quizOverview(actor(principal)); }
    @GetMapping("/quizzes/leaderboard")
    public List<LeaderboardRow> leaderboard() { return service.leaderboard(); }

    @PostMapping("/feedback")
    public ResponseEntity<?> submitFeedback(@Valid @RequestBody FeedbackWrite body, Authentication authentication, HttpServletRequest request) {
        UUID user = authentication instanceof JwtAuthenticationToken token ? actor(token) : null;
        UUID id = service.submitFeedback(body, user, request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(java.util.Map.of("id", id, "message", "Your message has been received."));
    }
    @GetMapping("/admin/feedback")
    @PreAuthorize("@permissionAuthorizationService.has('feedback.manage')")
    public List<FeedbackItem> feedbackQueue(@RequestParam(required = false) String status) { return service.feedbackQueue(status); }
    @PutMapping("/admin/feedback/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('feedback.manage')")
    public ResponseEntity<Void> updateFeedback(@PathVariable UUID id, @Valid @RequestBody FeedbackStatus body, JwtAuthenticationToken principal) {
        service.updateFeedback(id, body.status(), actor(principal)); return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/admin/feedback/{id}")
    @PreAuthorize("@permissionAuthorizationService.has('feedback.manage')")
    public ResponseEntity<Void> deleteFeedback(@PathVariable UUID id) { service.deleteFeedback(id); return ResponseEntity.noContent().build(); }

    private static UUID actor(JwtAuthenticationToken token) { return UUID.fromString(token.getToken().getSubject()); }
    private static UUID optionalActor(Authentication authentication) {
        return authentication instanceof JwtAuthenticationToken token ? actor(token) : null;
    }
}
