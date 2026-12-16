package com.pentefino.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Removes all JDBC-backed sessions belonging to a user after a password change. */
@Service
public class SessionInvalidationService {
    private final JdbcTemplate jdbc;

    public SessionInvalidationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void invalidateFor(UserAccount user) {
        jdbc.update("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = ?", user.getEmailNormalized());
    }
}
