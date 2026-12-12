package com.shreshth.erp.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
        List<String> corsAllowedOrigins,
        LoginRateLimit loginRateLimit,
        Lockout lockout
) {
    public record LoginRateLimit(int maxAttempts, int windowSeconds) {}
    public record Lockout(int maxFailedAttempts, int durationMinutes) {}
}
