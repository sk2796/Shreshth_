package com.shreshth.erp.approvals;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface ApprovalLogRepository extends JpaRepository<ApprovalLog, UUID>, JpaSpecificationExecutor<ApprovalLog> {
    Optional<ApprovalLog> findFirstByReferenceTypeAndReferenceIdAndStatus(String referenceType, UUID referenceId, ApprovalStatus status);
}
