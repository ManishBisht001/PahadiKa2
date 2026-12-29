package com.pahadika.api.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class AuthDtos {
    private AuthDtos() { }
    public record RegisterRequest(@NotBlank @Size(min = 3, max = 40) String username,
                                  @NotBlank @Email @Size(max = 254) String email,
                                  @NotBlank @Size(min = 12, max = 128) String password) { }
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) { }
    public record ForgotPasswordRequest(@NotBlank @Email String email) { }
    public record ResetPasswordRequest(@NotBlank String token, @NotBlank @Size(min = 12, max = 128) String newPassword) { }
    public record AuthResponse(String accessToken, long expiresIn, UserProfile user) { }
    public record UserProfile(UUID id, String username, String displayName, String email, String bio, String profilePhotoUrl, List<String> roles) { }
    public record PublicUserProfile(UUID id, String username, String displayName, String bio, String profilePhotoUrl) { }
    public record UpdateProfileRequest(@NotBlank @Size(min = 3, max = 40) String username, @Size(max = 80) String displayName, @Size(max = 500) String bio) { }
    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 12, max = 128) String newPassword) { }
    public record MessageResponse(String message) { }
}
