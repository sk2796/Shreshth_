package com.shreshth.erp.packagingjobwork;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface PackagingJobWorkOrderRepository extends JpaRepository<PackagingJobWorkOrder, UUID>, JpaSpecificationExecutor<PackagingJobWorkOrder> {
    long countByTenantId(UUID tenantId);
    Optional<PackagingJobWorkOrder> findFirstByReceiptsOutputBatchId(UUID outputBatchId);
}
