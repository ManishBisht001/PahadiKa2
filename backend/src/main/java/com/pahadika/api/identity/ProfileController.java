package com.pahadika.api.identity;

import com.pahadika.api.identity.AuthDtos.UserProfile;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class ProfileController {
    private final IdentityService identities;
    public ProfileController(IdentityService identities) { this.identities = identities; }

    @GetMapping("/{id}")
    public AuthDtos.PublicUserProfile publicProfile(@PathVariable UUID id) { return identities.publicProfile(id); }

    @GetMapping("/me")
    public UserProfile me(JwtAuthenticationToken principal) { return identities.profile(UUID.fromString(principal.getToken().getSubject())); }

    @PutMapping("/me")
    public UserProfile update(JwtAuthenticationToken principal, @Valid @RequestBody AuthDtos.UpdateProfileRequest body) {
        return identities.updateProfile(UUID.fromString(principal.getToken().getSubject()), body);
    }

    @org.springframework.web.bind.annotation.PostMapping("/me/password")
    public org.springframework.http.ResponseEntity<Void> changePassword(JwtAuthenticationToken principal,
            @Valid @RequestBody AuthDtos.ChangePasswordRequest body) {
        identities.changePassword(UUID.fromString(principal.getToken().getSubject()), body);
        return org.springframework.http.ResponseEntity.noContent().build();
    }
}
