package com.pentefino.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;

@Service
public class AuthService {
    private final UserRepository users; private final AuthTokenRepository tokens; private final PasswordEncoder encoder; private final MailDelivery mail;
    private final SessionInvalidationService sessions;
    private final SecureRandom random = new SecureRandom();
    public AuthService(UserRepository users, AuthTokenRepository tokens, PasswordEncoder encoder, MailDelivery mail,
                       SessionInvalidationService sessions) {
        this.users = users; this.tokens = tokens; this.encoder = encoder; this.mail = mail; this.sessions = sessions;
    }

    @Transactional
    public void register(String email, String password) {
        var normalized = UserAccount.normalize(email);
        if (users.findByEmailNormalized(normalized).isPresent()) return;
        var user = users.save(UserAccount.pending(email, encoder.encode(password)));
        issue(user, AuthToken.Type.EMAIL_VERIFICATION, Duration.ofHours(24));
    }

    @Transactional
    public void verify(String rawToken) {
        var token = requireToken(rawToken, AuthToken.Type.EMAIL_VERIFICATION);
        var user = users.findById(token.getUserId()).orElseThrow(); user.verifyEmail(); token.consume();
    }

    @Transactional
    public void forgotPassword(String email) {
        users.findByEmailNormalized(UserAccount.normalize(email)).ifPresent(user -> issue(user, AuthToken.Type.PASSWORD_RESET, Duration.ofMinutes(30)));
    }

    @Transactional
    public void resendVerification(String email) {
        users.findByEmailNormalized(UserAccount.normalize(email))
                .filter(user -> user.getEmailVerifiedAt() == null)
                .ifPresent(user -> issue(user, AuthToken.Type.EMAIL_VERIFICATION, Duration.ofHours(24)));
    }

    @Transactional
    public void resetPassword(String rawToken, String password) {
        var token = requireToken(rawToken, AuthToken.Type.PASSWORD_RESET);
        var user = users.findById(token.getUserId()).orElseThrow();
        user.changePassword(encoder.encode(password));
        user.invalidateSessions();
        token.consume();
        users.saveAndFlush(user);
        sessions.invalidateFor(user);
    }

    @Transactional
    public void changePasswordAuthenticated(UUID userId, String currentPassword, String newPassword) {
        var user = users.findById(userId).orElseThrow();
        if (!encoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Senha atual incorreta");
        }
        if (currentPassword.equals(newPassword)) {
            throw new IllegalArgumentException("A nova senha deve ser diferente da atual");
        }
        user.changePassword(encoder.encode(newPassword));
        user.invalidateSessions();
        users.saveAndFlush(user);
        sessions.invalidateFor(user);
    }

    private void issue(UserAccount user, AuthToken.Type type, Duration ttl) {
        tokens.deleteForUserAndType(user.getId(), type);
        var raw = new byte[32]; random.nextBytes(raw); var value = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        tokens.save(new AuthToken(user.getId(), type, hash(value), Instant.now().plus(ttl)));
        if (type == AuthToken.Type.EMAIL_VERIFICATION) mail.sendVerification(user.getEmail(), value); else mail.sendPasswordReset(user.getEmail(), value);
    }

    private AuthToken requireToken(String raw, AuthToken.Type type) {
        var token = tokens.findByTokenHash(hash(raw)).filter(t -> t.getType() == type && t.usable(Instant.now())).orElseThrow(() -> new IllegalArgumentException("Token inválido ou expirado"));
        return token;
    }
    private static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
