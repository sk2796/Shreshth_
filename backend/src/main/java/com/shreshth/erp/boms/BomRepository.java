package com.shreshth.erp.boms;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface BomRepository extends JpaRepository<Bom, UUID>, JpaSpecificationExecutor<Bom> {
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
