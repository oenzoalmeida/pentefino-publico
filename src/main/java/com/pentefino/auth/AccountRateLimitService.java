package com.pentefino.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Account-scoped limiter for credential and mail-token endpoints. The IP limiter
 * remains in the servlet filter; this second key prevents one account from being
 * abused through many source addresses. Both are process-local and must be
 * replaced by a shared gateway/Redis limiter before horizontal scaling.
 */
@Service
public class AccountRateLimitService {
    private record Window(long startedAt, AtomicInteger count) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int limit;
    private final Duration window;

    public AccountRateLimitService(
            @Value("${app.security.rate-limit.account-requests-per-window:5}") int limit,
            @Value("${app.security.rate-limit.window-seconds:60}") long windowSeconds) {
        this.limit = Math.max(1, limit);
        this.window = Duration.ofSeconds(Math.max(1, windowSeconds));
    }

    public void check(String key) {
        var now = System.currentTimeMillis();
        var windowMs = window.toMillis();
        var current = windows.compute(key, (ignored, old) -> {
            if (old == null || now - old.startedAt >= windowMs) return new Window(now, new AtomicInteger(1));
            old.count.incrementAndGet();
            return old;
        });
        if (current.count.get() > limit) {
            long retryAfter = Math.max(1, (windowMs - (now - current.startedAt) + 999) / 1000);
            throw new RateLimitExceededException(retryAfter);
        }
    }
}
