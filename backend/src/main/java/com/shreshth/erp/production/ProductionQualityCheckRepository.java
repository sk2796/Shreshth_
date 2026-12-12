package com.shreshth.erp.production;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ProductionQualityCheckRepository extends JpaRepository<ProductionQualityCheck, UUID> {
    List<ProductionQualityCheck> findByProductionOrderIdOrderByCheckedAtDesc(UUID productionOrderId);
}
