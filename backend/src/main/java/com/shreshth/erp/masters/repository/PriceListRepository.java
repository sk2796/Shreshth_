package com.shreshth.erp.masters.repository;

import com.shreshth.erp.masters.entity.PriceList;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface PriceListRepository extends JpaRepository<PriceList, UUID>, JpaSpecificationExecutor<PriceList> {
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
    Optional<PriceList> findByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
