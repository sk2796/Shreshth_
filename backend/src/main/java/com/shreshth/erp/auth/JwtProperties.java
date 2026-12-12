package com.shreshth.erp.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        String secret,
        long accessExpirySeconds,
        long refreshExpirySeconds,
        String issuer
) {
}
