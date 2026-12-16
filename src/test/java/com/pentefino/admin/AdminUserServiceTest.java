package com.pentefino.admin;

import com.pentefino.auth.SessionInvalidationService;
import com.pentefino.auth.UserAccount;
import com.pentefino.auth.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminUserServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final SessionInvalidationService sessions = mock(SessionInvalidationService.class);
    private final AdminUserService service = new AdminUserService(users, sessions);

    private UserAccount adminAtivo() {
        return UserAccount.provisioned("a@example.com", "hash", UserAccount.Role.ADMIN);
    }

    @Test
    void selfChangeRejected() {
        var admin = adminAtivo();
        assertThatThrownBy(() -> service.updateStatus(admin.getId(), admin.getId(), false))
                .isInstanceOf(IllegalArgumentException.class);
        verify(users, never()).save(any());
    }

    @Test
    void pendingVerificationAccountCannotBeToggled() {
        var admin = adminAtivo();
        var pending = UserAccount.pending("p@example.com", "hash");
        when(users.findById(pending.getId())).thenReturn(java.util.Optional.of(pending));

        assertThatThrownBy(() -> service.updateStatus(admin.getId(), pending.getId(), true))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.updateStatus(admin.getId(), pending.getId(), false))
                .isInstanceOf(IllegalStateException.class);
        verify(users, never()).save(any());
    }

    @Test
    void lastActiveAdminCannotBeDisabled() {
        var actor = adminAtivo();
        var target = adminAtivo();
        when(users.findById(target.getId())).thenReturn(Optional.of(target));
        when(users.countByRoleAndStatus(UserAccount.Role.ADMIN, UserAccount.Status.ACTIVE)).thenReturn(1L);

        assertThatThrownBy(() -> service.updateStatus(actor.getId(), target.getId(), false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("último administrador");
        verify(users, never()).save(any());
        verify(sessions, never()).invalidateFor(any());
    }

    @Test
    void unknownUserIs404() {
        when(users.findById(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.updateStatus(UUID.randomUUID(), UUID.randomUUID(), false))
                .isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void disableInvalidatesSessions() {
        var actor = adminAtivo();
        var target = UserAccount.provisioned("c@example.com", "hash", UserAccount.Role.CLIENTE);
        when(users.findById(target.getId())).thenReturn(Optional.of(target));
        when(users.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var saved = service.updateStatus(actor.getId(), target.getId(), false);

        assertThat(saved.getStatus()).isEqualTo(UserAccount.Status.DISABLED);
        verify(sessions).invalidateFor(target);
    }

    @Test
    void listSortsByCreatedAtDesc() {
        when(users.findAll(any(Sort.class))).thenReturn(List.of());
        service.list();
        verify(users).findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
