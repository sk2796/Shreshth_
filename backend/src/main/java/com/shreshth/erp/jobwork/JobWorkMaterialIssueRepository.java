package com.shreshth.erp.jobwork;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JobWorkMaterialIssueRepository extends JpaRepository<JobWorkMaterialIssue, UUID> {
    long countByTenantId(UUID tenantId);
}
