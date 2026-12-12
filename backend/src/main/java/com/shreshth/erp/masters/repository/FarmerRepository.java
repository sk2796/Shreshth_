package com.shreshth.erp.masters.repository;

import com.shreshth.erp.masters.entity.Farmer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface FarmerRepository extends JpaRepository<Farmer, UUID>, JpaSpecificationExecutor<Farmer> {
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
    boolean existsByTenantIdAndPhone(UUID tenantId, String phone);
    boolean existsByTenantIdAndPhoneAndIdNot(UUID tenantId, String phone, UUID id);
    Optional<Farmer> findByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
