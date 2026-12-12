package com.shreshth.erp.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private final JwtProperties properties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        byte[] keyBytes = properties.secret().getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("app.jwt.secret must be at least 32 bytes long");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(User user, String tenantCode) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(properties.accessExpirySeconds());
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.issuer())
                .subject(user.getUsername())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claim("uid", user.getId().toString())
                .claim("tid", user.getTenantId().toString())
                .claim("tcode", tenantCode)
                .claim("role", user.getRole().name())
                .signWith(signingKey)
                .compact();
    }

    public AuthenticatedPrincipal parseAndValidate(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(properties.issuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.get("uid", String.class));
        UUID tenantId = UUID.fromString(claims.get("tid", String.class));
        String tenantCode = claims.get("tcode", String.class);
        Role role = Role.valueOf(claims.get("role", String.class));
        return new AuthenticatedPrincipal(userId, tenantId, tenantCode, claims.getSubject(), role);
    }
}
