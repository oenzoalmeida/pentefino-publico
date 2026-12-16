package com.pentefino.auth;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/account")
public class AccountController {
    private final CurrentUser currentUser;
    private final AccountDeletionService deletion;

    public AccountController(CurrentUser currentUser, AccountDeletionService deletion) {
        this.currentUser = currentUser;
        this.deletion = deletion;
    }

    /** Exclusão definitiva: apaga auditorias (com arquivos originais), tokens e o cadastro, e invalida a sessão. */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(Authentication auth, HttpServletRequest request) {
        var user = currentUser.require(auth);
        deletion.deleteAccount(user.getId());
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
    }
}
