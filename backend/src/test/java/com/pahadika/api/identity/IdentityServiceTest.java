package com.pahadika.api.identity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.pahadika.api.common.api.ApiException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class IdentityServiceTest {
    @Test
    void registrationHashesPasswordAndAssignsOnlyTheUserRole() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthenticationManager auth = mock(AuthenticationManager.class);
        var userId = java.util.UUID.randomUUID(); var sessionId = java.util.UUID.randomUUID();
        when(jdbc.queryForObject(startsWith("INSERT INTO users"), eq(java.util.UUID.class), any(), any(), any())).thenReturn(userId);
        when(jdbc.queryForObject(startsWith("INSERT INTO auth_sessions"), eq(java.util.UUID.class), any(), any(), any(), any(), any(), any())).thenReturn(sessionId);
        when(jdbc.queryForObject("SELECT token_version FROM users WHERE id=? AND account_status='ACTIVE'", Integer.class, userId)).thenReturn(0);
        doReturn(java.util.List.of(new AuthDtos.UserProfile(userId, "manish", "Manish", "manish@example.test", null, null, java.util.List.of("USER"))))
                .when(jdbc).query(eq("SELECT u.id,u.username,COALESCE(NULLIF(u.display_name,''),u.username) display_name,u.email,u.bio,u.profile_image_media_id FROM users u WHERE u.id=? AND u.account_status='ACTIVE'"), any(org.springframework.jdbc.core.RowMapper.class), eq(userId));
        var service = service(jdbc, auth);
        var result = service.register(new AuthDtos.RegisterRequest("Manish", "Manish@example.test", "A-correct-hill-password-2026"), "test", "127.0.0.1");

        assertEquals("manish", result.response().user().username());
        assertEquals(java.util.List.of("USER"), result.response().user().roles());
        assertNotEquals("A-correct-hill-password-2026", capturePasswordHash(jdbc));
        verify(jdbc).update(contains("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE code='USER'"), eq(userId));
        assertNotNull(result.refreshToken());
    }

    @Test
    void loginIssuesAccessAndRefreshTokensAfterCredentialsAreAccepted() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthenticationManager auth = mock(AuthenticationManager.class);
        var userId = java.util.UUID.randomUUID(); var sessionId = java.util.UUID.randomUUID();
        when(auth.authenticate(any())).thenReturn(UsernamePasswordAuthenticationToken.authenticated("manish@example.test", null, java.util.List.of()));
        when(jdbc.queryForObject(startsWith("SELECT id FROM users"), eq(java.util.UUID.class), any())).thenReturn(userId);
        when(jdbc.queryForObject(startsWith("INSERT INTO auth_sessions"), eq(java.util.UUID.class), any(), any(), any(), any(), any(), any())).thenReturn(sessionId);
        when(jdbc.queryForObject("SELECT token_version FROM users WHERE id=? AND account_status='ACTIVE'", Integer.class, userId)).thenReturn(0);
        doReturn(java.util.List.of(new AuthDtos.UserProfile(userId, "manish", "Manish", "manish@example.test", null, null, java.util.List.of("USER"))))
                .when(jdbc).query(eq("SELECT u.id,u.username,COALESCE(NULLIF(u.display_name,''),u.username) display_name,u.email,u.bio,u.profile_image_media_id FROM users u WHERE u.id=? AND u.account_status='ACTIVE'"), any(org.springframework.jdbc.core.RowMapper.class), eq(userId));
        IdentityService service = service(jdbc, auth);

        var result = service.login(new AuthDtos.LoginRequest("Manish@Example.test", "A-correct-hill-password-2026"), "test", "127.0.0.1");

        assertNotNull(result.response().accessToken());
        assertNotNull(result.refreshToken());
        assertEquals("manish@example.test", result.response().user().email());
        verify(auth).authenticate(argThat(authentication -> "manish@example.test".equals(authentication.getPrincipal())));
    }

    @Test
    void incorrectPasswordReturnsNeutralUnauthorizedResponse() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthenticationManager auth = mock(AuthenticationManager.class);
        when(auth.authenticate(any())).thenThrow(new BadCredentialsException("bad password"));
        IdentityService service = service(jdbc, auth);

        ApiException exception = assertThrows(ApiException.class,
                () -> service.login(new AuthDtos.LoginRequest("guest@example.test", "incorrect-password"), "test", "127.0.0.1"));
        assertEquals(401, exception.status().value());
        assertEquals("INVALID_CREDENTIALS", exception.code());
        verifyNoInteractions(jdbc);
    }

    @Test
    void passwordResetEmailsOnlyARawTokenWhoseHashIsStored() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthenticationManager auth = mock(AuthenticationManager.class);
        JavaMailSender mail = mock(JavaMailSender.class);
        var userId = java.util.UUID.randomUUID();
        doReturn(java.util.List.of(userId)).when(jdbc).query(
                eq("SELECT id FROM users WHERE email=? AND account_status='ACTIVE'"),
                any(org.springframework.jdbc.core.RowMapper.class), eq("guest@example.test"));
        IdentityService service = service(jdbc, auth, mail, "smtp.test");

        service.requestPasswordReset("Guest@Example.test");

        var message = org.mockito.ArgumentCaptor.forClass(org.springframework.mail.SimpleMailMessage.class);
        verify(mail).send(message.capture());
        var tokenMatch = java.util.regex.Pattern.compile("/reset-password\\?token=([A-Za-z0-9_-]+)")
                .matcher(message.getValue().getText());
        assertTrue(tokenMatch.find());
        var tokenHash = org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(jdbc).update(contains("INSERT INTO password_reset_tokens"), eq(userId), tokenHash.capture(), any(OffsetDateTime.class));
        assertEquals(IdentityService.hash(tokenMatch.group(1)), tokenHash.getValue());
    }

    @Test
    void consumingAResetTokenChangesThePasswordAndRevokesAllSessions() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AuthenticationManager auth = mock(AuthenticationManager.class);
        var userId = java.util.UUID.randomUUID();
        String rawToken = "one-time-reset-token";
        doReturn(java.util.List.of(Map.of("id", java.util.UUID.randomUUID(), "user_id", userId)))
                .when(jdbc).queryForList(contains("FROM password_reset_tokens WHERE token_hash=?"), eq(IdentityService.hash(rawToken)));
        IdentityService service = service(jdbc, auth);

        service.resetPassword(new AuthDtos.ResetPasswordRequest(rawToken, "New-Phase2-password-2026!"));

        var passwordHash = org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(jdbc).update(startsWith("UPDATE users SET password_hash="), passwordHash.capture(), eq(userId));
        assertNotEquals("New-Phase2-password-2026!", passwordHash.getValue());
        verify(jdbc).update(contains("UPDATE password_reset_tokens SET consumed_at=now()"), eq(userId));
        verify(jdbc).update(contains("UPDATE auth_sessions SET revoked_at=now(),revoke_reason='PASSWORD_RESET'"), eq(userId));
    }

    private static IdentityService service(JdbcTemplate jdbc, AuthenticationManager auth) {
        return service(jdbc, auth, mock(JavaMailSender.class), "");
    }

    private static IdentityService service(JdbcTemplate jdbc, AuthenticationManager auth, JavaMailSender mail, String smtpHost) {
        byte[] secret = new byte[32];
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(secret, "HmacSHA256")));
        return new IdentityService(jdbc, new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2), auth,
                new AccessTokenService(encoder, "pahadika-api", "pahadika-api", Duration.ofMinutes(5)),
                mail, Duration.ofDays(30), Duration.ofMinutes(30), "http://localhost:5173", "noreply@pahadika.local", smtpHost);
    }

    private static String capturePasswordHash(JdbcTemplate jdbc) {
        var captor = org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(jdbc).queryForObject(startsWith("INSERT INTO users"), eq(java.util.UUID.class), any(), any(), captor.capture());
        return captor.getValue().toString();
    }
}
