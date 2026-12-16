package com.pentefino.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountRateLimitServiceTest {
    @Test
    void blocksRepeatedRequestsForTheSameAccountAndOperation() {
        var limiter = new AccountRateLimitService(1, 60);
        limiter.check("login|user@example.com");
        assertThatThrownBy(() -> limiter.check("login|user@example.com"))
                .isInstanceOf(RateLimitExceededException.class);
    }
}
