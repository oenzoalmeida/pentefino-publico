package com.pentefino.auth;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AuthServiceChangePasswordTest {

    private AuthService service(UserRepository users) {
        var sessions = mock(SessionInvalidationService.class);
        return new AuthService(users, mock(AuthTokenRepository.class), new BCryptPasswordEncoder(4), mock(MailDelivery.class), sessions);
    }

    @Test
    void changesPasswordClearsFlagAndInvalidatesSessions() {
        var users = mock(UserRepository.class);
        var encoder = new BCryptPasswordEncoder(4);
        var user = UserAccount.provisioned("central@example.com", encoder.encode("temp123456"), UserAccount.Role.ADMIN);
        user.requirePasswordChange();
        var before = user.getPasswordHash();
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        var service = service(users);

        service.changePasswordAuthenticated(user.getId(), "temp123456", "novaSenhaForte1");

        assertThat(user.isMustChangePassword()).isFalse();
        assertThat(user.getPasswordHash()).isNotEqualTo(before);
        assertThat(encoder.matches("novaSenhaForte1", user.getPasswordHash())).isTrue();
        verify(users).saveAndFlush(user);
    }

    @Test
    void rejectsWrongCurrentPassword() {
        var users = mock(UserRepository.class);
        var encoder = new BCryptPasswordEncoder(4);
        var user = UserAccount.provisioned("central@example.com", encoder.encode("temp123456"), UserAccount.Role.ADMIN);
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service(users).changePasswordAuthenticated(user.getId(), "errada12345", "novaSenhaForte1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Senha atual incorreta");
    }

    @Test
    void rejectsSamePassword() {
        var users = mock(UserRepository.class);
        var encoder = new BCryptPasswordEncoder(4);
        var user = UserAccount.provisioned("central@example.com", encoder.encode("temp123456"), UserAccount.Role.ADMIN);
        when(users.findById(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service(users).changePasswordAuthenticated(user.getId(), "temp123456", "temp123456"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("diferente");
    }
}
