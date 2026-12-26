package com.pahadika.api.identity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class AccessTokenService {
    private final JwtEncoder encoder;
    private final String issuer;
    private final String audience;
    private final long ttlSeconds;

    public AccessTokenService(JwtEncoder encoder,
            @Value("${pahadika.security.jwt.issuer}") String issuer,
            @Value("${pahadika.security.jwt.audience}") String audience,
            @Value("${pahadika.security.jwt.access-token-ttl}") java.time.Duration ttl) {
        this.encoder = encoder; this.issuer = issuer; this.audience = audience; this.ttlSeconds = ttl.toSeconds();
        if (ttlSeconds <= 0) throw new IllegalArgumentException("Access token lifetime must be positive");
    }

    public String issue(UUID userId, List<String> roles, UUID sessionId, int tokenVersion) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).audience(List.of(audience)).subject(userId.toString())
                .issuedAt(now).expiresAt(now.plusSeconds(ttlSeconds)).claim("token_use", "access").claim("roles", roles)
                .claim("sid", sessionId.toString()).claim("token_version", tokenVersion).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
    public long expiresIn() { return ttlSeconds; }
}
