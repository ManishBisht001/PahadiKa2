package com.pahadika.api.admin;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {
    private final JdbcTemplate jdbc;
    public AdminController(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @GetMapping("/overview")
    @PreAuthorize("@permissionAuthorizationService.has('admin.dashboard.read')")
    public Overview overview(JwtAuthenticationToken principal) {
        UUID actor = UUID.fromString(principal.getToken().getSubject());
        int users = jdbc.queryForObject("SELECT count(*) FROM users WHERE account_status='ACTIVE'", Integer.class);
        int mediaPending = jdbc.queryForObject("SELECT count(*) FROM media_assets WHERE publication_state='PRIVATE'", Integer.class);
        jdbc.update("INSERT INTO admin_audit_logs(actor_id,action_code,target_type,details) VALUES (?,'admin.dashboard.viewed','dashboard','{}'::jsonb)", actor);
        return new Overview(users, mediaPending);
    }
    public record Overview(int activeUsers, int privateMediaAssets) { }
}
