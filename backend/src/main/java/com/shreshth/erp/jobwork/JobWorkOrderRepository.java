package com.shreshth.erp.jobwork;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface JobWorkOrderRepository extends JpaRepository<JobWorkOrder, UUID>, JpaSpecificationExecutor<JobWorkOrder> {
    long countByTenantId(UUID tenantId);
}
