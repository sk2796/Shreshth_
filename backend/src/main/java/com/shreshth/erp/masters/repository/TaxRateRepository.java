package com.shreshth.erp.masters.repository;

import com.shreshth.erp.masters.entity.TaxRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface TaxRateRepository extends JpaRepository<TaxRate, UUID>, JpaSpecificationExecutor<TaxRate> {
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
    Optional<TaxRate> findByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
