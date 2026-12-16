package com.pentefino.auth;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.mockito.Mockito.*;

class SessionInvalidationServiceTest {
    @Test
    void deletesAllSessionsForNormalizedPrincipal() {
        var jdbc = mock(JdbcTemplate.class);
        var service = new SessionInvalidationService(jdbc);
        var user = UserAccount.pending("User@Example.com", "hash");

        service.invalidateFor(user);

        verify(jdbc).update("DELETE FROM SPRING_SESSION WHERE PRINCIPAL_NAME = ?", "user@example.com");
    }
}
