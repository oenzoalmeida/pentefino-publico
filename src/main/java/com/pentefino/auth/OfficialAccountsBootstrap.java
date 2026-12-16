package com.pentefino.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.bootstrap-users.enabled", havingValue = "true")
public class OfficialAccountsBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String clientEmail;
    private final String clientPassword;

    public OfficialAccountsBootstrap(UserRepository users, PasswordEncoder encoder,
            @Value("${app.bootstrap-users.admin-email:}") String adminEmail,
            @Value("${app.bootstrap-users.admin-password:}") String adminPassword,
            @Value("${app.bootstrap-users.client-email:}") String clientEmail,
            @Value("${app.bootstrap-users.client-password:}") String clientPassword) {
        this.users = users;
        this.encoder = encoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.clientEmail = clientEmail;
        this.clientPassword = clientPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        validate();
        provision(adminEmail, adminPassword, UserAccount.Role.ADMIN);
        provision(clientEmail, clientPassword, UserAccount.Role.CLIENTE);
    }

    private void provision(String email, String password, UserAccount.Role role) {
        var normalized = UserAccount.normalize(email);
        var passwordHash = encoder.encode(password);
        var account = users.findByEmailNormalized(normalized)
                .orElseGet(() -> UserAccount.provisioned(email, passwordHash, role));
        if (account.getId() != null && users.findByEmailNormalized(normalized).isPresent()) {
            account.reconcileProvisioned(email, passwordHash, role);
        }
        users.save(account);
    }

    private void validate() {
        requireCredential("ADMIN_EMAIL", adminEmail);
        requirePassword("ADMIN_PASSWORD", adminPassword);
        requireCredential("CLIENT_EMAIL", clientEmail);
        requirePassword("CLIENT_PASSWORD", clientPassword);
        if (UserAccount.normalize(adminEmail).equals(UserAccount.normalize(clientEmail))) {
            throw new IllegalStateException("ADMIN_EMAIL e CLIENT_EMAIL devem ser diferentes");
        }
    }

    private static void requireCredential(String name, String value) {
        if (value == null || value.isBlank() || !value.contains("@")) {
            throw new IllegalStateException(name + " deve conter um e-mail válido");
        }
    }

    private static void requirePassword(String name, String value) {
        if (value == null || value.length() < 10 || value.length() > 128) {
            throw new IllegalStateException(name + " deve ter entre 10 e 128 caracteres");
        }
    }
}
