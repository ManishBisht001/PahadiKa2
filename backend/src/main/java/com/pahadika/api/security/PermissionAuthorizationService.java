package com.pahadika.api.security;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

@Component("permissionAuthorizationService")
public class PermissionAuthorizationService {
    private final JdbcTemplate jdbc;
    public PermissionAuthorizationService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public boolean has(String permission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) return false;
        try {
            UUID userId = UUID.fromString(token.getToken().getSubject());
            Integer count = jdbc.queryForObject("SELECT count(*) FROM user_roles ur JOIN role_permissions rp ON rp.role_id = ur.role_id JOIN permissions p ON p.id = rp.permission_id WHERE ur.user_id = ? AND p.code = ?", Integer.class, userId, permission);
            return count != null && count > 0;
        } catch (IllegalArgumentException exception) { return false; }
    }
}
