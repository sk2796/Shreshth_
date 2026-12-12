package com.shreshth.erp.common;

import com.shreshth.erp.tenant.TenantContext;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

import java.util.UUID;

@MappedSuperclass
@FilterDef(
        name = BaseTenantEntity.TENANT_FILTER_NAME,
        parameters = @ParamDef(name = BaseTenantEntity.TENANT_ID_PARAM, type = UUID.class),
        defaultCondition = "tenant_id = :tenantId",
        applyToLoadByKey = true
)
@Filter(name = BaseTenantEntity.TENANT_FILTER_NAME)
public abstract class BaseTenantEntity extends BaseAuditableEntity {

    public static final String TENANT_FILTER_NAME = "tenantFilter";
    public static final String TENANT_ID_PARAM = "tenantId";

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private UUID tenantId;

    public UUID getTenantId() {
        return tenantId;
    }

    public void setTenantId(UUID tenantId) {
        this.tenantId = tenantId;
    }

    @PrePersist
    protected void assignAndVerifyTenantOnPersist() {
        UUID current = TenantContext.getCurrentTenantId().orElse(null);
        if (this.tenantId == null) {
            if (current == null) {
                throw new DomainException.TenantIsolationException("Tenant context is missing on entity creation");
            }
            this.tenantId = current;
        } else if (current != null && !current.equals(this.tenantId)) {
            throw new DomainException.TenantIsolationException("Cross-tenant write rejected");
        }
    }

    @PreUpdate
    @PreRemove
    protected void verifyTenantOnMutate() {
        UUID current = TenantContext.getCurrentTenantId().orElse(null);
        if (current != null && !current.equals(this.tenantId)) {
            throw new DomainException.TenantIsolationException("Cross-tenant mutation rejected");
        }
    }
}
