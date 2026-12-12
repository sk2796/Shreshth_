package com.shreshth.erp.tenant;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TenantService {

    private final TenantRepository tenantRepository;
    private final AuditService auditService;

    public TenantService(TenantRepository tenantRepository, AuditService auditService) {
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public TenantDto getCurrentTenant() {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));
        return toDto(tenant);
    }

    @Transactional
    public TenantDto updateCurrentTenantSettings(TenantSettingsRequest request) {
        if (request.expectedYieldMin().compareTo(request.expectedYieldMax()) > 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "expectedYieldMin must be less than or equal to expectedYieldMax");
        }
        UUID tenantId = TenantContext.getRequiredTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));

        TenantDto oldSnapshot = toDto(tenant);
        tenant.setName(request.name().trim());
        tenant.setGstin(blankToNull(request.gstin()));
        tenant.setStateCode(blankToNull(request.stateCode()));
        tenant.setAddress(blankToNull(request.address()));
        tenant.setPhone(blankToNull(request.phone()));
        tenant.setEmail(blankToNull(request.email()));
        tenant.setExpectedYieldMin(request.expectedYieldMin());
        tenant.setExpectedYieldMax(request.expectedYieldMax());

        Tenant saved = tenantRepository.save(tenant);
        TenantDto newSnapshot = toDto(saved);
        auditService.record("Tenant", saved.getId().toString(), AuditAction.UPDATE, oldSnapshot, newSnapshot,
                "Updated tenant settings");
        return newSnapshot;
    }

    public static TenantDto toDto(Tenant tenant) {
        return new TenantDto(
                tenant.getId(),
                tenant.getCode(),
                tenant.getName(),
                tenant.getGstin(),
                tenant.getStateCode(),
                tenant.getAddress(),
                tenant.getPhone(),
                tenant.getEmail(),
                tenant.getExpectedYieldMin(),
                tenant.getExpectedYieldMax(),
                tenant.isActive(),
                tenant.getCreatedAt(),
                tenant.getUpdatedAt()
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
