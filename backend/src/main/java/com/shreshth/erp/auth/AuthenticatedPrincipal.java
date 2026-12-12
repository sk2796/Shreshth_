package com.shreshth.erp.auth;

import java.util.UUID;

public record AuthenticatedPrincipal(
        UUID userId,
        UUID tenantId,
        String tenantCode,
        String username,
        Role role
) {
}
