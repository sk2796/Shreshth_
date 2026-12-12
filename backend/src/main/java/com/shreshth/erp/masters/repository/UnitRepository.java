package com.shreshth.erp.masters.repository;

import com.shreshth.erp.masters.entity.Unit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface UnitRepository extends JpaRepository<Unit, UUID>, JpaSpecificationExecutor<Unit> {
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
    Optional<Unit> findByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
