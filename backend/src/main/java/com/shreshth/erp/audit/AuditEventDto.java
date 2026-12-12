package com.shreshth.erp.audit;

import java.time.Instant;
import java.util.UUID;

public record AuditEventDto(
        UUID id,
        String actor,
        AuditAction action,
        String entityType,
        String entityId,
        Instant occurredAt,
        String oldValue,
        String newValue,
        String correlationId,
        String summary
) {
}
