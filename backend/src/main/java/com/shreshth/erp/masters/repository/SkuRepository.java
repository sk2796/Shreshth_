package com.shreshth.erp.masters.repository;

import com.shreshth.erp.masters.entity.Sku;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface SkuRepository extends JpaRepository<Sku, UUID>, JpaSpecificationExecutor<Sku> {
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
    Optional<Sku> findByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
