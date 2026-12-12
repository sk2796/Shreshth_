package com.shreshth.erp.auth;

import com.shreshth.erp.common.DomainException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginRateLimiter {

    private final SecurityProperties properties;
    private final ConcurrentHashMap<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    public LoginRateLimiter(SecurityProperties properties) {
        this.properties = properties;
    }

    public void checkAndRecordAttempt(String key) {
        int maxAttempts = properties.loginRateLimit().maxAttempts();
        int windowSeconds = properties.loginRateLimit().windowSeconds();
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(windowSeconds);

        Deque<Instant> timestamps = attempts.computeIfAbsent(key, _ -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxAttempts) {
                throw new DomainException.RateLimitExceededException(
                        "Too many login attempts. Please retry after " + windowSeconds + " seconds.");
            }
            timestamps.addLast(now);
        }
    }

    public void reset(String key) {
        attempts.remove(key);
    }
}
