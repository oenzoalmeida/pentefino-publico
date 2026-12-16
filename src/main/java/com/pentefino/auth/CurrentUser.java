package com.pentefino.auth;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
public class CurrentUser {
    private final UserRepository users;
    public CurrentUser(UserRepository users) { this.users = users; }
    public UserAccount require(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) throw new IllegalStateException("Usuário não autenticado");
        return users.findByEmailNormalized(UserAccount.normalize(authentication.getName())).orElseThrow();
    }
    public UUID id(Authentication authentication) { return require(authentication).getId(); }
}
