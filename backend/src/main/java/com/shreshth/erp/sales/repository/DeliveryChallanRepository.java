package com.shreshth.erp.sales.repository;

import com.shreshth.erp.sales.entity.DeliveryChallan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface DeliveryChallanRepository extends JpaRepository<DeliveryChallan, UUID>, JpaSpecificationExecutor<DeliveryChallan> {
    long countByTenantId(UUID tenantId);
}
