package com.pentefino.auth;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "auth_tokens")
public class AuthToken {
    public enum Type { EMAIL_VERIFICATION, PASSWORD_RESET }
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Type type;
    @Column(name = "token_hash", nullable = false, unique = true, length = 64) private String tokenHash;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "consumed_at") private Instant consumedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected AuthToken() {}
    public AuthToken(UUID userId, Type type, String tokenHash, Instant expiresAt) {
        this.id = UUID.randomUUID(); this.userId = userId; this.type = type; this.tokenHash = tokenHash;
        this.expiresAt = expiresAt; this.createdAt = Instant.now();
    }
    public boolean usable(Instant now) { return consumedAt == null && expiresAt.isAfter(now); }
    public void consume() { consumedAt = Instant.now(); }
    public UUID getUserId() { return userId; }
    public Type getType() { return type; }
}
