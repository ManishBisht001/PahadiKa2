package com.pahadika.api.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Component
public class AdminAuditInterceptor implements HandlerInterceptor, WebMvcConfigurer {
    private final JdbcTemplate jdbc;
    public AdminAuditInterceptor(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    @Override public void addInterceptors(InterceptorRegistry registry) { registry.addInterceptor(this).addPathPatterns("/api/v1/admin/**"); }

    @Override public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception exception) {
        String method = request.getMethod();
        if ("GET".equals(method) || "HEAD".equals(method) || response.getStatus() >= 400) return;
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) return;
        UUID actor;
        try { actor = UUID.fromString(token.getToken().getSubject()); } catch (RuntimeException ignored) { return; }
        String path = request.getRequestURI();
        String[] pieces = path.split("/");
        String target = pieces.length > 4 ? pieces[4].replaceAll("[^a-zA-Z0-9_-]", "") : "admin";
        UUID targetId = null;
        if (pieces.length > 5) try { targetId = UUID.fromString(pieces[pieces.length - 1]); } catch (IllegalArgumentException ignored) { }
        String action = switch (method) {
            case "POST" -> "admin.created";
            case "PUT", "PATCH" -> "admin.updated";
            case "DELETE" -> "admin.deleted";
            default -> "admin.changed";
        };
        if (path.contains("moderation") || path.contains("feedback")) action = method.equals("DELETE") ? "admin.deleted" : "admin.moderated";
        try {
            jdbc.update("INSERT INTO admin_audit_logs(actor_id,action_code,target_type,target_id,details) VALUES (?,?,?,?,jsonb_build_object('method',?,'status',?))",
                    actor, action, target, targetId, method, response.getStatus());
        } catch (RuntimeException ignored) {
            // Audit failures must not alter a response that already completed; they also never include request data.
        }
    }
}
