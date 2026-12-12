package com.shreshth.erp.production;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProductionAdjustmentRepository extends JpaRepository<ProductionAdjustment, UUID> {
    long countByTenantId(UUID tenantId);
    List<ProductionAdjustment> findByProductionOrderIdOrderByAdjustmentDateAscCreatedAtAsc(UUID productionOrderId);
}
