package com.shreshth.erp.packing;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface PackingOrderRepository extends JpaRepository<PackingOrder, UUID>, JpaSpecificationExecutor<PackingOrder> {
    long countByTenantId(UUID tenantId);
    Optional<PackingOrder> findFirstByOutputBatchId(UUID outputBatchId);
}
