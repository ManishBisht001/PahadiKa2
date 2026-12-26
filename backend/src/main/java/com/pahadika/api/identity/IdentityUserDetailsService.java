package com.pahadika.api.identity;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class IdentityUserDetailsService implements UserDetailsService {
    private final JdbcTemplate jdbc;
    public IdentityUserDetailsService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        List<UserDetails> records = jdbc.query("SELECT id, email, password_hash, account_status FROM users WHERE email = ?",
                (rs, row) -> User.withUsername(rs.getString("email")).password(rs.getString("password_hash"))
                        .disabled(!"ACTIVE".equals(rs.getString("account_status")))
                        .authorities(jdbc.query("SELECT r.code FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ?",
                                (roleRs, roleRow) -> new SimpleGrantedAuthority("ROLE_" + roleRs.getString(1)), rs.getObject("id")))
                        .build(), email.toLowerCase());
        if (records.isEmpty()) throw new UsernameNotFoundException("Account not found");
        return records.getFirst();
    }
}
