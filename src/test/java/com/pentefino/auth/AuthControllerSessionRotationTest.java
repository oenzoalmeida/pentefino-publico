package com.pentefino.auth;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AuthControllerSessionRotationTest {
    @Test
    void loginChangesExistingSessionIdentifierAndKeepsAuthentication() {
        var service = mock(AuthService.class);
        var manager = mock(AuthenticationManager.class);
        var currentUser = mock(CurrentUser.class);
        var auth = new UsernamePasswordAuthenticationToken("user@example.com", null, java.util.List.of());
        var user = UserAccount.pending("user@example.com", "hash");
        when(manager.authenticate(any())).thenReturn(auth);
        when(currentUser.require(auth)).thenReturn(user);
        var controller = new AuthController(service, manager, currentUser);
        var request = new MockHttpServletRequest();
        var oldId = request.getSession(true).getId();

        controller.login(new AuthController.Credentials("user@example.com", "password123"), request,
                new MockHttpServletResponse());

        HttpSession session = request.getSession(false);
        assertThat(session.getId()).isNotEqualTo(oldId);
        assertThat(auth.isAuthenticated()).isTrue();
    }
}
