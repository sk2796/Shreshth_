package com.shreshth.erp.auth;

import com.shreshth.erp.common.DomainException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginRateLimiterTest {

    @Test
    void blocksAfterExceedingWindowAttemptsAndResets() {
        SecurityProperties props = new SecurityProperties(
                List.of("http://localhost:5173"),
                new SecurityProperties.LoginRateLimit(3, 60),
                new SecurityProperties.Lockout(5, 15)
        );
        LoginRateLimiter limiter = new LoginRateLimiter(props);

        String key = "127.0.0.1:shreshth:admin";
        assertThatNoException().isThrownBy(() -> {
            limiter.checkAndRecordAttempt(key);
            limiter.checkAndRecordAttempt(key);
            limiter.checkAndRecordAttempt(key);
        });

        assertThatThrownBy(() -> limiter.checkAndRecordAttempt(key))
                .isInstanceOf(DomainException.RateLimitExceededException.class);

        limiter.reset(key);
        assertThatNoException().isThrownBy(() -> limiter.checkAndRecordAttempt(key));
    }
}
