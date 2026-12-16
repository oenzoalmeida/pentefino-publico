package com.pentefino.auth;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class UserAccount {
    public enum Status { PENDING_VERIFICATION, ACTIVE, DISABLED }
    public enum Role { CLIENTE, ADMIN }

    @Id private UUID id;
    @Column(nullable = false, length = 320) private String email;
    @Column(name = "email_normalized", nullable = false, unique = true, length = 320) private String emailNormalized;
    @Column(name = "password_hash", nullable = false) private String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Status status;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Role role;
    @Column(name = "email_verified_at") private Instant emailVerifiedAt;
    @Column(name = "password_changed_at", nullable = false) private Instant passwordChangedAt;
    @Column(name = "session_version", nullable = false) private long sessionVersion;
    @Column(name = "must_change_password", nullable = false) private boolean mustChangePassword;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected UserAccount() {}

    public static UserAccount pending(String email, String passwordHash) {
        var now = Instant.now();
        var user = new UserAccount();
        user.id = UUID.randomUUID();
        user.email = email.trim();
        user.emailNormalized = normalize(email);
        user.passwordHash = passwordHash;
        user.status = Status.PENDING_VERIFICATION;
        user.role = Role.CLIENTE;
        user.passwordChangedAt = now;
        user.createdAt = now;
        user.updatedAt = now;
        return user;
    }

    public static String normalize(String email) { return email.trim().toLowerCase(java.util.Locale.ROOT); }
    public void verifyEmail() { status = Status.ACTIVE; emailVerifiedAt = Instant.now(); updatedAt = emailVerifiedAt; }
    public void changePassword(String hash) { passwordHash = hash; passwordChangedAt = Instant.now(); updatedAt = passwordChangedAt; mustChangePassword = false; }
    public void invalidateSessions() { sessionVersion++; updatedAt = Instant.now(); }
    public void disable() { status = Status.DISABLED; updatedAt = Instant.now(); }
    public void activate() { status = Status.ACTIVE; updatedAt = Instant.now(); }
    public void requirePasswordChange() { mustChangePassword = true; updatedAt = Instant.now(); }
    public static UserAccount provisioned(String email, String passwordHash, Role role) {
        var user = pending(email, passwordHash);
        user.role = role;
        user.verifyEmail();
        return user;
    }
    public void reconcileProvisioned(String email, String passwordHash, Role role) {
        var now = Instant.now();
        this.email = email.trim();
        this.emailNormalized = normalize(email);
        this.passwordHash = passwordHash;
        this.passwordChangedAt = now;
        this.role = role;
        this.status = Status.ACTIVE;
        if (this.emailVerifiedAt == null) this.emailVerifiedAt = now;
        this.updatedAt = now;
    }
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getEmailNormalized() { return emailNormalized; }
    public String getPasswordHash() { return passwordHash; }
    public Status getStatus() { return status; }
    public Role getRole() { return role; }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public Instant getCreatedAt() { return createdAt; }
}
