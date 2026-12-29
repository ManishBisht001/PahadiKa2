package com.pahadika.api.identity;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.Arrays;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final String COOKIE = "pahadika_refresh";
    private final IdentityService identities;
    private final Duration refreshTtl;
    private final Set<String> frontendOrigins;
    private final boolean secureCookie;

    public AuthController(IdentityService identities,
            @Value("${pahadika.security.jwt.refresh-token-ttl}") Duration refreshTtl,
            @Value("${pahadika.frontend-origins}") String frontendOrigins,
            @Value("${pahadika.security.refresh-cookie.secure}") boolean secureCookie) {
        this.identities = identities; this.refreshTtl = refreshTtl;
        this.frontendOrigins = Arrays.stream(frontendOrigins.split(",")).map(String::trim).filter(value -> !value.isEmpty()).collect(java.util.stream.Collectors.toUnmodifiableSet());
        this.secureCookie = secureCookie;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthDtos.AuthResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest body, HttpServletRequest request) {
        var result = identities.register(body, request.getHeader("User-Agent"), request.getRemoteAddr());
        return authResult(result, HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDtos.AuthResponse> login(@Valid @RequestBody AuthDtos.LoginRequest body, HttpServletRequest request) {
        var result = identities.login(body, request.getHeader("User-Agent"), request.getRemoteAddr());
        return authResult(result, HttpStatus.OK);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthDtos.AuthResponse> refresh(@CookieValue(value = COOKIE, required = false) String token,
            HttpServletRequest request) {
        requireTrustedOrigin(request);
        return authResult(identities.refresh(token, request.getHeader("User-Agent"), request.getRemoteAddr()), HttpStatus.OK);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(value = COOKIE, required = false) String token,
            HttpServletRequest request) {
        requireTrustedOrigin(request);
        identities.logout(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, clearCookie().toString()).build();
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<AuthDtos.MessageResponse> forgotPassword(@Valid @RequestBody AuthDtos.ForgotPasswordRequest body) {
        identities.requestPasswordReset(body.email());
        return ResponseEntity.accepted().body(new AuthDtos.MessageResponse("If the account exists, password reset instructions will be sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<AuthDtos.MessageResponse> resetPassword(@Valid @RequestBody AuthDtos.ResetPasswordRequest body) {
        identities.resetPassword(body);
        return ResponseEntity.ok(new AuthDtos.MessageResponse("Password updated. Please sign in again."));
    }

    private ResponseEntity<AuthDtos.AuthResponse> authResult(IdentityService.AuthResult result, HttpStatus status) {
        return ResponseEntity.status(status).header(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken()).toString()).body(result.response());
    }

    private ResponseCookie refreshCookie(String token) {
        return ResponseCookie.from(COOKIE, token).httpOnly(true).secure(secureCookie).sameSite("Strict")
                .path("/api/v1/auth").maxAge(refreshTtl).build();
    }

    private ResponseCookie clearCookie() {
        return ResponseCookie.from(COOKIE, "").httpOnly(true).secure(secureCookie).sameSite("Strict")
                .path("/api/v1/auth").maxAge(Duration.ZERO).build();
    }

    private void requireTrustedOrigin(HttpServletRequest request) {
        if (!frontendOrigins.contains(request.getHeader("Origin")) || !"1".equals(request.getHeader("X-Pahadika-Auth"))) {
            throw new com.pahadika.api.common.api.ApiException(HttpStatus.FORBIDDEN, "UNTRUSTED_AUTH_REQUEST", "This session request was rejected.");
        }
    }
}
