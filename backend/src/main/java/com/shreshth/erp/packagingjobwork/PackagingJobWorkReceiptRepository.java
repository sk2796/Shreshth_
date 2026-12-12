package com.shreshth.erp.packagingjobwork;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface PackagingJobWorkReceiptRepository extends JpaRepository<PackagingJobWorkReceipt, UUID> {
    long countByTenantId(UUID tenantId);
}
