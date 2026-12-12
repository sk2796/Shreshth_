package com.shreshth.erp.procurement.repository;

import com.shreshth.erp.procurement.entity.PurchaseIndent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface PurchaseIndentRepository extends JpaRepository<PurchaseIndent, UUID>, JpaSpecificationExecutor<PurchaseIndent> {
    long countByTenantId(UUID tenantId);
}
