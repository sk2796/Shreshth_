package com.shreshth.erp.tenant;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TenantDto(
        UUID id,
        String code,
        String name,
        String gstin,
        String stateCode,
        String address,
        String phone,
        String email,
        BigDecimal expectedYieldMin,
        BigDecimal expectedYieldMax,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
}
