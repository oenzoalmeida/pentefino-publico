package com.pentefino.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.*;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import org.springframework.security.config.Customizer;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
    @Bean UserDetailsService userDetailsService(UserRepository users) {
        return username -> {
            var user = users.findByEmailNormalized(UserAccount.normalize(username)).orElseThrow(() -> new UsernameNotFoundException("Credenciais inválidas"));
            return User.withUsername(user.getEmailNormalized()).password(user.getPasswordHash())
                    .roles(user.getRole().name()).disabled(user.getStatus() != UserAccount.Status.ACTIVE).build();
        };
    }
    // Boot autoconfigura o DaoAuthenticationProvider a partir dos beans UserDetailsService +
    // PasswordEncoder (o construtor sem argumentos e os setters foram removidos no Spring Security 7).
    @Bean AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception { return configuration.getAuthenticationManager(); }
    @Bean MustChangePasswordFilter mustChangePasswordFilter(CurrentUser currentUser) {
        return new MustChangePasswordFilter(currentUser);
    }
    @Bean SecurityFilterChain security(HttpSecurity http, MetricsTokenFilter metricsTokenFilter,
            MustChangePasswordFilter mustChangePasswordFilter,
            @Value("${app.csrf-cookie-same-site:}") String csrfCookieSameSite) throws Exception {
        var csrf = CookieCsrfTokenRepository.withHttpOnlyFalse(); csrf.setCookiePath("/");
        if (!csrfCookieSameSite.isBlank()) {
            // Quando o SPA é servido de outro domínio (ex.: Cloudflare Pages), o navegador não
            // reenvia o cookie XSRF-TOKEN em requisições cross-site sem SameSite=None; Secure —
            // o Spring Security então rejeita todo POST com 403, mesmo com o token correto no
            // header. Default vazio = comportamento idêntico ao atual (mesmo domínio).
            csrf.setCookieCustomizer(cookie -> cookie.secure(true).sameSite(csrfCookieSameSite));
        }
        return http
                .cors(Customizer.withDefaults())
                // O handler padrão (XorCsrfTokenRequestAttributeHandler) mascara o token contra
                // ataques BREACH, assumindo que ele é lido de um atributo de request renderizado em
                // HTML server-side. Um SPA lê o valor bruto do cookie XSRF-TOKEN e o devolve como
                // header verbatim — com o handler padrão, essa comparação SEMPRE falha (o valor
                // enviado nunca bate com o token mascarado esperado). CsrfTokenRequestAttributeHandler
                // (sem máscara) é a configuração documentada pelo próprio Spring Security para SPAs
                // com CookieCsrfTokenRepository. Sem isso, nenhuma requisição mutável autentica.
                .csrf(c -> c.csrfTokenRepository(csrf).csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .addFilterBefore(metricsTokenFilter, BasicAuthenticationFilter.class)
                .addFilterAfter(csrfCookieFilter(), BasicAuthenticationFilter.class)
                .addFilterAfter(mustChangePasswordFilter, BasicAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/health", "/actuator/health", "/actuator/prometheus",
                                "/api/v1/auth/register", "/api/v1/auth/login",
                                "/api/v1/auth/email-verification", "/api/v1/auth/email-verification/resend",
                                "/api/v1/auth/password/forgot", "/api/v1/auth/password/reset").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .formLogin(f -> f.disable()).httpBasic(b -> b.disable())
                .logout(l -> l.disable())
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> res.sendError(HttpServletResponse.SC_UNAUTHORIZED)))
                .headers(h -> h.frameOptions(f -> f.deny()).contentTypeOptions(c -> {}))
                .build();
    }

    /**
     * Com o handler padrão do Spring Security 6 (resolução preguiçosa/BREACH-safe do CsrfToken),
     * o cookie XSRF-TOKEN só é gravado quando o token é efetivamente lido. Um SPA nunca faz essa
     * leitura sozinho, então nenhuma requisição mutável (login, upload, etc.) teria o cookie
     * disponível. Este filtro força a leitura em toda requisição, exatamente como recomendado
     * pela documentação do Spring Security para SPAs.
     */
    private OncePerRequestFilter csrfCookieFilter() {
        return new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
                var token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
                if (token != null) response.setHeader("X-XSRF-TOKEN", token.getToken());
                chain.doFilter(request, response);
            }
        };
    }
}
