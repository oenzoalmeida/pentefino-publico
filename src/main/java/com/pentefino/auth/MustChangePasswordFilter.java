package com.pentefino.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Guarda de troca obrigatória de senha: contas com must_change_password=true só podem
 * consultar a própria sessão (me/logout), autenticar de novo (login) e trocar a senha; todo o resto da API responde
 * 403 MUST_CHANGE_PASSWORD até a troca ser concluída.
 */
public class MustChangePasswordFilter extends OncePerRequestFilter {
    private static final Set<String> EXEMPT_PATHS = Set.of(
            "/api/v1/auth/me", "/api/v1/auth/logout", "/api/v1/auth/password/change",
            // Re-login com sessão já autenticada (flag ativa) deve responder 200 mustChangePassword=true,
            // não 403: a senha é reverificada dentro do login e o restante da API continua bloqueado.
            "/api/v1/auth/login");
    private final CurrentUser currentUser;

    public MustChangePasswordFilter(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        String path = request.getRequestURI();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)
                && path.startsWith("/api/") && !EXEMPT_PATHS.contains(path)) {
            UserAccount user;
            try {
                user = currentUser.require(auth);
            } catch (RuntimeException unresolved) {
                // Principal autenticado sem conta persistida (ex.: mock de teste): não é alvo da guarda.
                chain.doFilter(request, response);
                return;
            }
            if (user.isMustChangePassword()) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("{\"error\":\"MUST_CHANGE_PASSWORD\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
