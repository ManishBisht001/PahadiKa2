package com.pahadika.api.identity;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BootstrapAdminRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);
    private final JdbcTemplate jdbc; private final PasswordEncoder encoder;
    private final String email; private final String password;
    public BootstrapAdminRunner(JdbcTemplate jdbc, PasswordEncoder encoder,
            @Value("${pahadika.bootstrap.admin-email:}") String email,
            @Value("${pahadika.bootstrap.admin-password:}") String password) {
        this.jdbc = jdbc; this.encoder = encoder; this.email = email; this.password = password;
    }
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() && password.isBlank()) return;
        if (email.isBlank() || password.length() < 12) throw new IllegalStateException("Set BOOTSTRAP_ADMIN_EMAIL and a BOOTSTRAP_ADMIN_PASSWORD of at least 12 characters together.");
        Integer found = jdbc.queryForObject("SELECT count(*) FROM users WHERE email=?", Integer.class, email.toLowerCase());
        if (found != null && found > 0) { log.info("Configured bootstrap admin already exists; no role was changed"); return; }
        UUID id = jdbc.queryForObject("INSERT INTO users(username,email,password_hash,email_verified) VALUES (?,?,?,true) RETURNING id", UUID.class,
                "admin-" + UUID.randomUUID().toString().substring(0, 8), email.toLowerCase(), encoder.encode(password));
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE code='SUPER_ADMIN'", id);
        jdbc.update("INSERT INTO admin_audit_logs(actor_id,action_code,target_type,target_id,details) VALUES (?,?,?,?,?::jsonb)", id, "bootstrap.super_admin.created", "user", id, "{}");
        log.info("Created bootstrap SUPER_ADMIN account for {}", email.toLowerCase());
    }
}
