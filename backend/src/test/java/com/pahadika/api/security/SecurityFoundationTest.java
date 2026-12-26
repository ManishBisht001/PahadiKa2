package com.pahadika.api.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.pahadika.api.identity.AccessTokenService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class SecurityFoundationTest {
    private final byte[] secret = new byte[32];

    @Test
    void argon2PasswordEncoderVerifiesOnlyTheCorrectPassword() {
        Argon2PasswordEncoder encoder = new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2);
        String encoded = encoder.encode("Correct-hill-password-2026");
        assertTrue(encoded.startsWith("$argon2id$"));
        assertTrue(encoder.matches("Correct-hill-password-2026", encoded));
        assertFalse(encoder.matches("wrong-password", encoded));
    }

    @Test
    void accessTokensDecodeAndRejectTamperingAndExpiry() {
        var key = new SecretKeySpec(secret, "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        AccessTokenService tokens = new AccessTokenService(encoder, "pahadika-api", "pahadika-api", Duration.ofMinutes(5));
        JwtDecoder decoder = new SecurityConfiguration().jwtDecoder(key, "pahadika-api", "pahadika-api");
        String token = tokens.issue(java.util.UUID.randomUUID(), List.of("USER"), java.util.UUID.randomUUID(), 0);
        assertEquals("access", decoder.decode(token).getClaimAsString("token_use"));
        assertThrows(JwtException.class, () -> decoder.decode(token.substring(0, token.length() - 2) + "aa"));

        Instant past = Instant.now().minusSeconds(120);
        String expiredToken = encoder.encode(org.springframework.security.oauth2.jwt.JwtEncoderParameters.from(
                org.springframework.security.oauth2.jwt.JwsHeader.with(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256).build(),
                org.springframework.security.oauth2.jwt.JwtClaimsSet.builder().issuer("pahadika-api").audience(List.of("pahadika-api"))
                        .subject(java.util.UUID.randomUUID().toString()).issuedAt(past).expiresAt(past.plusSeconds(30))
                        .claim("token_use", "access").build())).getTokenValue();
        assertThrows(JwtException.class, () -> decoder.decode(expiredToken));
    }

    @Test
    void databasePermissionCheckAllowsOnlyAssignedPermission() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        PermissionAuthorizationService permissions = new PermissionAuthorizationService(jdbc);
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "HS256").subject("8bd5d5ad-0d97-45d0-8e73-150139dbb0ad")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(), any())).thenReturn(1, 0);
        assertTrue(permissions.has("admin.dashboard.read"));
        assertFalse(permissions.has("roles.manage"));
    }

    @Test
    void accessAuthenticationRequiresAnActiveSessionAndCurrentTokenVersion() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        var converter = new SessionAwareJwtAuthenticationConverter(jdbc);
        var userId = java.util.UUID.randomUUID();
        var sessionId = java.util.UUID.randomUUID();
        when(jdbc.queryForObject(contains("SELECT EXISTS"), eq(Boolean.class), eq(userId), any(), eq(sessionId)))
                .thenReturn(true, false);
        Jwt current = Jwt.withTokenValue("current").header("alg", "HS256").subject(userId.toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60))
                .claim("sid", sessionId.toString()).claim("token_version", 0).claim("roles", List.of("USER")).build();

        var authentication = converter.convert(current);
        assertTrue(authentication.isAuthenticated());
        assertTrue(authentication.getAuthorities().stream().anyMatch(authority -> authority.getAuthority().equals("ROLE_USER")));

        Jwt revoked = Jwt.withTokenValue("revoked").header("alg", "HS256").subject(userId.toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60))
                .claim("sid", sessionId.toString()).claim("token_version", 1).claim("roles", List.of("USER")).build();
        assertThrows(org.springframework.security.oauth2.server.resource.InvalidBearerTokenException.class,
                () -> converter.convert(revoked));
    }

    @AfterEach
    void clearSecurityContext() { SecurityContextHolder.clearContext(); }
}
