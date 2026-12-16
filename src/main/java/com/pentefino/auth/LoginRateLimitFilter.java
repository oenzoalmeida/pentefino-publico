package com.pentefino.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Small, process-local abuse limiter for phase 1. It intentionally does not
 * change persistence or UX. In a multi-instance deployment, use a shared
 * gateway/Redis limiter; this fallback limits each instance independently.
 */
@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {
    private record Window(long startedAt, AtomicInteger count) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int limit;
    private final Duration window;
    private final boolean enabled;

    @Autowired
    public LoginRateLimitFilter(
            @Value("${app.security.rate-limit.requests-per-window:10}") int limit,
            @Value("${app.security.rate-limit.window-seconds:60}") long windowSeconds,
            @Value("${app.security.rate-limit.enabled:true}") boolean enabled) {
        this.limit = Math.max(1, limit);
        this.window = Duration.ofSeconds(Math.max(1, windowSeconds));
        this.enabled = enabled;
    }

    LoginRateLimitFilter(int limit, long windowSeconds) {
        this(limit, windowSeconds, true);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!enabled || !isLimitedEndpoint(request)) {
            chain.doFilter(request, response);
            return;
        }
        var key = clientIp(request) + "|" + request.getMethod() + "|" + request.getRequestURI();
        var now = System.currentTimeMillis();
        var windowMs = window.toMillis();
        var current = windows.compute(key, (ignored, old) -> {
            if (old == null || now - old.startedAt >= windowMs) return new Window(now, new AtomicInteger(1));
            old.count.incrementAndGet();
            return old;
        });
        if (current.count.get() > limit) {
            long retryAfter = Math.max(1, (windowMs - (now - current.startedAt) + 999) / 1000);
            response.setStatus(429);
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
            response.setContentType("application/json");
            response.getWriter().write("{\"detail\":\"Muitas tentativas. Tente novamente mais tarde.\",\"code\":\"RATE_LIMITED\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    /**
     * IP real do cliente para o rate limit. Em produção a topologia é
     * cliente -> Caddy -> app (rede Docker privada; a porta 8080 não é exposta),
     * e o Caddy sempre ANEXA o IP do cliente como ÚLTIMO item do X-Forwarded-For.
     * Os itens anteriores podem ser forjados pelo cliente — e o
     * forward-headers-strategy=framework usa justamente o PRIMEIRO item no
     * getRemoteAddr — então o limite usa o último item, que o cliente não controla.
     * Sem proxy na frente (dev/local), cai no endereço da conexão.
     */
    static String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            String[] parts = xff.split(",");
            String last = parts[parts.length - 1].trim();
            if (!last.isEmpty()) return last;
        }
        return request.getRemoteAddr();
    }

    private static boolean isLimitedEndpoint(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) return false;
        var path = request.getRequestURI();
        return path.equals("/api/v1/auth/login")
                || path.equals("/api/v1/auth/register")
                || path.equals("/api/v1/auth/password/forgot")
                || path.equals("/api/v1/auth/email-verification/resend")
                || path.equals("/api/v1/audits");
    }
}
