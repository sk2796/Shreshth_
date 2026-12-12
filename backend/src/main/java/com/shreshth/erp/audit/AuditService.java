package com.shreshth.erp.audit;

import com.shreshth.erp.common.CorrelationIdFilter;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.tenant.TenantContext;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditEventRepository auditEventRepository;
    private final JsonMapper jsonMapper;

    public AuditService(AuditEventRepository auditEventRepository, JsonMapper jsonMapper) {
        this.auditEventRepository = auditEventRepository;
        this.jsonMapper = jsonMapper;
    }

    @Transactional
    public void record(
            String entityType,
            String entityId,
            AuditAction action,
            Object oldValue,
            Object newValue,
            String summary
    ) {
        UUID tenantId = TenantContext.getCurrentTenantId().orElse(null);
        if (tenantId == null) {
            return;
        }
        recordForTenant(tenantId, resolveActor(), entityType, entityId, action, oldValue, newValue, summary);
    }

    @Transactional
    public void recordForTenant(
            UUID tenantId,
            String actor,
            String entityType,
            String entityId,
            AuditAction action,
            Object oldValue,
            Object newValue,
            String summary
    ) {
        AuditEvent event = new AuditEvent();
        event.setTenantId(tenantId);
        event.setActor(actor != null ? actor : "system");
        event.setAction(action);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setOccurredAt(Instant.now());
        event.setOldValue(toJson(oldValue));
        event.setNewValue(toJson(newValue));
        event.setCorrelationId(MDC.get(CorrelationIdFilter.MDC_KEY));
        event.setSummary(summary);
        auditEventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditEventDto> search(
            String entityType,
            String entityId,
            AuditAction action,
            String actor,
            Pageable pageable
    ) {
        Specification<AuditEvent> spec = Specification.where((root, _, cb) -> cb.conjunction());
        if (entityType != null && !entityType.isBlank()) {
            spec = spec.and((root, _, cb) -> cb.equal(cb.lower(root.get("entityType")), entityType.trim().toLowerCase()));
        }
        if (entityId != null && !entityId.isBlank()) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("entityId"), entityId.trim()));
        }
        if (action != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("action"), action));
        }
        if (actor != null && !actor.isBlank()) {
            spec = spec.and((root, _, cb) -> cb.like(cb.lower(root.get("actor")), "%" + actor.trim().toLowerCase() + "%"));
        }

        Page<AuditEventDto> page = auditEventRepository.findAll(spec, pageable).map(AuditService::toDto);
        return PageResponse.from(page);
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        return jsonMapper.writeValueAsString(value);
    }

    private String resolveActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return "system";
        }
        return auth.getName();
    }

    private static AuditEventDto toDto(AuditEvent event) {
        return new AuditEventDto(
                event.getId(),
                event.getActor(),
                event.getAction(),
                event.getEntityType(),
                event.getEntityId(),
                event.getOccurredAt(),
                event.getOldValue(),
                event.getNewValue(),
                event.getCorrelationId(),
                event.getSummary()
        );
    }
}
