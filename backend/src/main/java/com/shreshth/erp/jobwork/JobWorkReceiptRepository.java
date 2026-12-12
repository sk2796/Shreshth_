package com.shreshth.erp.jobwork;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JobWorkReceiptRepository extends JpaRepository<JobWorkReceipt, UUID> {
    long countByTenantId(UUID tenantId);
}
