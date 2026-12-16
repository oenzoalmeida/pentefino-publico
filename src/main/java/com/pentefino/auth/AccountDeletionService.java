package com.pentefino.auth;

import com.pentefino.audit.AuditRepository;
import com.pentefino.audit.AuditService;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Apaga definitivamente a conta do usuário: auditorias (com arquivos), tokens de e-mail/senha e o cadastro. */
@Service
public class AccountDeletionService {
    private final AuditRepository audits;
    private final AuditService auditService;
    private final AuthTokenRepository tokens;
    private final UserRepository users;
    private final SessionInvalidationService sessions;

    public AccountDeletionService(AuditRepository audits, AuditService auditService, AuthTokenRepository tokens,
                                  UserRepository users, SessionInvalidationService sessions) {
        this.audits = audits;
        this.auditService = auditService;
        this.tokens = tokens;
        this.users = users;
        this.sessions = sessions;
    }

    @Transactional
    public void deleteAccount(java.util.UUID userId) {
        var user = users.findById(userId).orElseThrow();
        audits.findByUserIdOrderByCreatedAtDesc(userId, Pageable.unpaged())
                .forEach(audit -> auditService.delete(userId, audit.getId()));
        tokens.deleteByUserId(userId);
        sessions.invalidateFor(user);
        users.delete(user);
    }
}
