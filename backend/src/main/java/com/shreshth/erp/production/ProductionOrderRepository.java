package com.shreshth.erp.production;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface ProductionOrderRepository extends JpaRepository<ProductionOrder, UUID>, JpaSpecificationExecutor<ProductionOrder> {
    long countByTenantId(UUID tenantId);
    boolean existsByTenantIdAndBatchNumberIgnoreCase(UUID tenantId, String batchNumber);
}
