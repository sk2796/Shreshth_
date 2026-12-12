package com.shreshth.erp.auth;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private final JwtProperties props = new JwtProperties(
            "unit-test-secret-key-with-more-than-64-characters-1234567890abcdef",
            900,
            604800,
            "shreshth-erp"
    );
    private final JwtService jwtService = new JwtService(props);

    @Test
    void generatesAndValidatesTenantAndRoleClaims() {
        UUID tenantId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setTenantId(tenantId);
        user.setUsername("production_mgr");
        user.setRole(Role.PRODUCTION);

        String token = jwtService.generateAccessToken(user, "SHRESHTH");
        AuthenticatedPrincipal principal = jwtService.parseAndValidate(token);

        assertThat(principal.userId()).isEqualTo(userId);
        assertThat(principal.tenantId()).isEqualTo(tenantId);
        assertThat(principal.tenantCode()).isEqualTo("SHRESHTH");
        assertThat(principal.username()).isEqualTo("production_mgr");
        assertThat(principal.role()).isEqualTo(Role.PRODUCTION);
    }

    @Test
    void rejectsTamperedToken() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setTenantId(UUID.randomUUID());
        user.setUsername("admin");
        user.setRole(Role.ADMIN);

        String token = jwtService.generateAccessToken(user, "SHRESHTH");
        String tampered = token.substring(0, token.length() - 4) + "XXXX";

        assertThatThrownBy(() -> jwtService.parseAndValidate(tampered))
                .isInstanceOf(JwtException.class);
    }
}
