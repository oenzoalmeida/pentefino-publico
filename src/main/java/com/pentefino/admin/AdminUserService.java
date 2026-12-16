package com.pentefino.admin;

import com.pentefino.auth.SessionInvalidationService;
import com.pentefino.auth.UserAccount;
import com.pentefino.auth.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Gestão de usuários pelo proprietário (ADMIN): listagem e ativação/desativação.
 * Desativar corta o acesso na hora — login já rejeita conta DISABLED (UserDetailsService)
 * e as sessões JDBC da conta são apagadas na mesma transação.
 */
@Service
public class AdminUserService {
    private final UserRepository users;
    private final SessionInvalidationService sessions;

    public AdminUserService(UserRepository users, SessionInvalidationService sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    public List<UserAccount> list() {
        return users.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Transactional
    public UserAccount updateStatus(UUID adminId, UUID targetId, boolean active) {
        if (adminId.equals(targetId)) {
            throw new IllegalArgumentException("Sua própria conta não pode ser alterada pelo painel");
        }
        var target = users.findById(targetId).orElseThrow(() -> new NoSuchElementException("Usuário não encontrado"));
        if (!active && target.getRole() == UserAccount.Role.ADMIN && target.getStatus() == UserAccount.Status.ACTIVE) {
            long remaining = users.countByRoleAndStatus(UserAccount.Role.ADMIN, UserAccount.Status.ACTIVE) - 1;
            if (remaining <= 0) {
                throw new IllegalStateException("Não é possível desativar o último administrador ativo");
            }
        }
        // Barreira de verificação de e-mail: conta pendente não entra no toggle ACTIVE<->DISABLED
        // pelo painel — nem ativa (contornaria a verificação) nem desativa (perderia o estado pendente).
        if (target.getStatus() == UserAccount.Status.PENDING_VERIFICATION) {
            throw new IllegalStateException("Conta com verificação de e-mail pendente não pode ser alterada pelo painel");
        }
        if (active) {
            target.activate();
        } else {
            target.disable();
            sessions.invalidateFor(target);
        }
        return users.save(target);
    }
}
