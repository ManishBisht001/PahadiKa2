package com.pahadika.api.identity;

import com.pahadika.api.common.api.ApiException;
import com.pahadika.api.identity.AuthDtos.AuthResponse;
import com.pahadika.api.identity.AuthDtos.UserProfile;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdentityService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final AuthenticationManager authenticationManager;
    private final AccessTokenService accessTokens;
    private final JavaMailSender mailSender;
    private final Duration refreshTtl;
    private final Duration resetTtl;
    private final String frontendOrigin;
    private final String mailFrom;
    private final String smtpHost;

    public IdentityService(JdbcTemplate jdbc, PasswordEncoder passwords, AuthenticationManager authenticationManager,
            AccessTokenService accessTokens, JavaMailSender mailSender,
            @Value("${pahadika.security.jwt.refresh-token-ttl}") Duration refreshTtl,
            @Value("${pahadika.security.jwt.reset-token-ttl}") Duration resetTtl,
            @Value("${pahadika.frontend-origin}") String frontendOrigin,
            @Value("${pahadika.mail.from}") String mailFrom,
            @Value("${spring.mail.host:}") String smtpHost) {
        this.jdbc = jdbc; this.passwords = passwords; this.authenticationManager = authenticationManager;
        this.accessTokens = accessTokens; this.mailSender = mailSender; this.refreshTtl = refreshTtl;
        this.resetTtl = resetTtl; this.frontendOrigin = frontendOrigin; this.mailFrom = mailFrom; this.smtpHost = smtpHost;
    }

    @Transactional
    public AuthResult register(AuthDtos.RegisterRequest request, String userAgent, String ip) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String username = canonicalUsername(request.username());
        try {
            UUID id = jdbc.queryForObject("INSERT INTO users(username,email,password_hash) VALUES (?,?,?) RETURNING id",
                    UUID.class, username, email, passwords.encode(request.password()));
            jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE code='USER'", id);
            return createSession(id, userAgent, ip);
        } catch (DuplicateKeyException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "ACCOUNT_EXISTS", "An account with that username or email already exists.");
        }
    }

    @Transactional
    public AuthResult login(AuthDtos.LoginRequest request, String userAgent, String ip) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        try { authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password())); }
        catch (org.springframework.security.core.AuthenticationException exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Email or password is incorrect.");
        }
        UUID id = jdbc.queryForObject("SELECT id FROM users WHERE email=? AND account_status='ACTIVE'", UUID.class, email);
        return createSession(id, userAgent, ip);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResult refresh(String rawToken, String userAgent, String ip) {
        if (rawToken == null || rawToken.isBlank()) throw unauthorized();
        List<Map<String, Object>> matches = jdbc.queryForList("SELECT id,user_id,family_id,expires_at,revoked_at FROM auth_sessions WHERE refresh_token_hash=? FOR UPDATE", hash(rawToken));
        if (matches.isEmpty()) throw unauthorized();
        Map<String, Object> row = matches.getFirst();
        UUID sessionId = (UUID) row.get("id");
        UUID userId = (UUID) row.get("user_id");
        UUID familyId = (UUID) row.get("family_id");
        if (row.get("revoked_at") != null) {
            jdbc.update("UPDATE auth_sessions SET revoked_at=COALESCE(revoked_at,now()), revoke_reason='REUSE_DETECTED' WHERE family_id=?", familyId);
            throw unauthorized();
        }
        Object expiryValue = row.get("expires_at");
        Instant expires = expiryValue instanceof java.time.OffsetDateTime offset ? offset.toInstant()
                : ((java.sql.Timestamp) expiryValue).toInstant();
        if (!expires.isAfter(Instant.now())) {
            jdbc.update("UPDATE auth_sessions SET revoked_at=now(),revoke_reason='EXPIRED' WHERE id=?", sessionId);
            throw unauthorized();
        }
        String nextRaw = randomToken();
        UUID nextId = insertSession(userId, familyId, nextRaw, userAgent, ip);
        jdbc.update("UPDATE auth_sessions SET revoked_at=now(),last_used_at=now(),revoke_reason='ROTATED',replaced_by_session_id=? WHERE id=?", nextId, sessionId);
        return new AuthResult(accessResponse(userId, nextId), nextRaw);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        jdbc.update("UPDATE auth_sessions SET revoked_at=COALESCE(revoked_at,now()),revoke_reason=COALESCE(revoke_reason,'LOGOUT') WHERE refresh_token_hash=?", hash(rawToken));
    }

    public UserProfile profile(UUID id) {
        List<UserProfile> rows = jdbc.query("SELECT u.id,u.username,COALESCE(NULLIF(u.display_name,''),u.username) display_name,u.email,u.bio,u.profile_image_media_id FROM users u WHERE u.id=? AND u.account_status='ACTIVE'",
                (rs, n) -> profileFrom(rs.getObject("id", UUID.class), rs.getString("username"), rs.getString("display_name"), rs.getString("email"), rs.getString("bio"), (UUID) rs.getObject("profile_image_media_id")), id);
        if (rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "The requested user was not found.");
        return rows.getFirst();
    }

    public AuthDtos.PublicUserProfile publicProfile(UUID id) {
        List<AuthDtos.PublicUserProfile> rows = jdbc.query("SELECT id,username,COALESCE(NULLIF(display_name,''),username) display_name,bio,profile_image_media_id FROM users WHERE id=? AND account_status='ACTIVE'",
                (rs, n) -> new AuthDtos.PublicUserProfile(rs.getObject("id", UUID.class), rs.getString("username"), rs.getString("display_name"), rs.getString("bio"),
                        rs.getObject("profile_image_media_id") == null ? null : "/media/" + rs.getObject("profile_image_media_id", UUID.class)), id);
        if (rows.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "The requested user was not found.");
        return rows.getFirst();
    }

    @Transactional
    public UserProfile updateProfile(UUID id, AuthDtos.UpdateProfileRequest request) {
        try {
            int count = jdbc.update("UPDATE users SET username=?,display_name=?,bio=?,updated_at=now() WHERE id=? AND account_status='ACTIVE'",
                    canonicalUsername(request.username()), cleanDisplayName(request.displayName()), request.bio() == null ? null : request.bio().trim(), id);
            if (count == 0) throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "The account was not found.");
        } catch (DuplicateKeyException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "USERNAME_EXISTS", "That username is already in use.");
        }
        return profile(id);
    }

    @Transactional
    public void changePassword(UUID id, AuthDtos.ChangePasswordRequest request) {
        String stored = jdbc.query("SELECT password_hash FROM users WHERE id=? AND account_status='ACTIVE'", rs -> rs.next() ? rs.getString(1) : null, id);
        if (stored == null) throw new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "The account was not found.");
        if (!passwords.matches(request.currentPassword(), stored)) throw new ApiException(HttpStatus.BAD_REQUEST, "CURRENT_PASSWORD_INVALID", "The current password is incorrect.");
        jdbc.update("UPDATE users SET password_hash=?,token_version=token_version+1,updated_at=now() WHERE id=?", passwords.encode(request.newPassword()), id);
        jdbc.update("UPDATE auth_sessions SET revoked_at=now(),revoke_reason='PASSWORD_CHANGED' WHERE user_id=? AND revoked_at IS NULL", id);
    }

    @Transactional
    public void requestPasswordReset(String email) {
        List<UUID> userIds = jdbc.query("SELECT id FROM users WHERE email=? AND account_status='ACTIVE'", (rs, n) -> rs.getObject(1, UUID.class), email.trim().toLowerCase(Locale.ROOT));
        if (userIds.isEmpty() || smtpHost.isBlank()) return;
        UUID userId = userIds.getFirst();
        String raw = randomToken();
        jdbc.update("UPDATE password_reset_tokens SET consumed_at=now() WHERE user_id=? AND consumed_at IS NULL", userId);
        jdbc.update("INSERT INTO password_reset_tokens(user_id,token_hash,expires_at) VALUES (?,?,?)", userId, hash(raw), java.time.OffsetDateTime.ofInstant(Instant.now().plus(resetTtl), java.time.ZoneOffset.UTC));
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailFrom); message.setTo(email); message.setSubject("Reset your PahadiKa password");
        message.setText("Use this one-time link to reset your password: " + frontendOrigin + "/reset-password?token=" + raw + "\n\nIf you did not request this, you can ignore this message.");
        mailSender.send(message);
    }

    @Transactional
    public void resetPassword(AuthDtos.ResetPasswordRequest request) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT id,user_id FROM password_reset_tokens WHERE token_hash=? AND consumed_at IS NULL AND expires_at>now() FOR UPDATE", hash(request.token()));
        if (rows.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "RESET_TOKEN_INVALID", "This password reset link is invalid or expired.");
        Map<String, Object> row = rows.getFirst();
        UUID tokenId = (UUID) row.get("id"); UUID userId = (UUID) row.get("user_id");
        jdbc.update("UPDATE users SET password_hash=?,token_version=token_version+1,updated_at=now() WHERE id=?", passwords.encode(request.newPassword()), userId);
        jdbc.update("UPDATE password_reset_tokens SET consumed_at=now() WHERE user_id=? AND consumed_at IS NULL", userId);
        jdbc.update("UPDATE auth_sessions SET revoked_at=now(),revoke_reason='PASSWORD_RESET' WHERE user_id=? AND revoked_at IS NULL", userId);
    }

    private AuthResult createSession(UUID userId, String userAgent, String ip) {
        String raw = randomToken(); UUID family = UUID.randomUUID();
        UUID sessionId = insertSession(userId, family, raw, userAgent, ip);
        return new AuthResult(accessResponse(userId, sessionId), raw);
    }

    private UUID insertSession(UUID userId, UUID family, String raw, String userAgent, String ip) {
        return jdbc.queryForObject("INSERT INTO auth_sessions(user_id,family_id,refresh_token_hash,expires_at,user_agent,remote_address) VALUES (?,?,?,?,?,?::inet) RETURNING id",
                UUID.class, userId, family, hash(raw), java.time.OffsetDateTime.ofInstant(Instant.now().plus(refreshTtl), java.time.ZoneOffset.UTC), safe(userAgent, 512), safe(ip, 64));
    }

    private AuthResponse accessResponse(UUID userId, UUID sessionId) {
        UserProfile user = profile(userId);
        Integer tokenVersion = jdbc.queryForObject("SELECT token_version FROM users WHERE id=? AND account_status='ACTIVE'", Integer.class, userId);
        return new AuthResponse(accessTokens.issue(userId, user.roles(), sessionId, tokenVersion), accessTokens.expiresIn(), user);
    }

    private UserProfile profileFrom(UUID id, String username, String displayName, String email, String bio, UUID photoId) {
        List<String> roles = jdbc.query("SELECT r.code FROM roles r JOIN user_roles ur ON ur.role_id=r.id WHERE ur.user_id=? ORDER BY r.code", (rs, n) -> rs.getString(1), id);
        return new UserProfile(id, username, displayName, email, bio, photoId == null ? null : "/media/" + photoId, roles);
    }
    private static String cleanDisplayName(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    private static ApiException unauthorized() { return new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_INVALID", "Your session has expired. Please sign in again."); }
    private static String canonicalUsername(String username) {
        String canonical = username.trim().toLowerCase(Locale.ROOT);
        if (!canonical.matches("[a-z0-9][a-z0-9._-]{2,39}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_USERNAME", "Use 3 to 40 letters, numbers, dots, underscores, or hyphens; start with a letter or number.");
        }
        return canonical;
    }
    private static String randomToken() { byte[] bytes = new byte[32]; RANDOM.nextBytes(bytes); return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes); }
    public static String hash(String value) {
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }
    private static String safe(String value, int max) { if (value == null) return null; return value.substring(0, Math.min(value.length(), max)); }
    public record AuthResult(AuthResponse response, String refreshToken) { }
}
