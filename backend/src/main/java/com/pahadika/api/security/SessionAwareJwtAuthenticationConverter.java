package com.pahadika.api.security;

import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

@Component
public class SessionAwareJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final JdbcTemplate jdbc;
    private final JwtAuthenticationConverter authorities = new JwtAuthenticationConverter();

    public SessionAwareJwtAuthenticationConverter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        authorities.setJwtGrantedAuthoritiesConverter(roles);
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID userId;
        UUID sessionId;
        int tokenVersion;
        try {
            userId = UUID.fromString(jwt.getSubject());
            sessionId = UUID.fromString(jwt.getClaimAsString("sid"));
            Object versionClaim = jwt.getClaim("token_version");
            if (!(versionClaim instanceof Number version)) throw invalidToken();
            tokenVersion = version.intValue();
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw invalidToken();
        }

        Boolean current = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM users u
                    JOIN auth_sessions s ON s.user_id = u.id
                    WHERE u.id = ? AND u.account_status = 'ACTIVE' AND u.token_version = ?
                      AND s.id = ? AND s.revoked_at IS NULL AND s.expires_at > now()
                )
                """, Boolean.class, userId, tokenVersion, sessionId);
        if (!Boolean.TRUE.equals(current)) throw invalidToken();
        return authorities.convert(jwt);
    }

    private static InvalidBearerTokenException invalidToken() {
        return new InvalidBearerTokenException("The access token is no longer valid.");
    }
}
