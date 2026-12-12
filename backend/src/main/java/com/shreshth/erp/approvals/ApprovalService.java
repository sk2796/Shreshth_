package com.shreshth.erp.approvals;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ApprovalService {

    public record ApprovalLogDto(
            UUID id,
            ApprovalType approvalType,
            String referenceType,
            UUID referenceId,
            ApprovalStatus status,
            String requestedBy,
            Instant requestedAt,
            String approvedBy,
            Instant approvedAt,
            String reason,
            String comments
    ) {}

    public record DecisionRequest(String comments) {}

    private final ApprovalLogRepository repository;
    private final AuditService auditService;

    public ApprovalService(ApprovalLogRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional
    public ApprovalLog recordPending(ApprovalType type, String referenceType, UUID referenceId, String reason) {
        ApprovalLog log = new ApprovalLog();
        log.setApprovalType(type);
        log.setReferenceType(referenceType);
        log.setReferenceId(referenceId);
        log.setStatus(ApprovalStatus.PENDING);
        log.setRequestedBy(currentActor());
        log.setRequestedAt(Instant.now());
        log.setReason(reason);
        ApprovalLog saved = repository.save(log);
        auditService.record("ApprovalLog", saved.getId().toString(), AuditAction.CREATE, null, toDto(saved),
                "Approval requested: " + type + " for " + referenceType);
        return saved;
    }

    @Transactional
    public ApprovalLog recordAutoApproved(ApprovalType type, String referenceType, UUID referenceId, String reason, String comments) {
        String actor = currentActor();
        Instant now = Instant.now();
        ApprovalLog log = new ApprovalLog();
        log.setApprovalType(type);
        log.setReferenceType(referenceType);
        log.setReferenceId(referenceId);
        log.setStatus(ApprovalStatus.APPROVED);
        log.setRequestedBy(actor);
        log.setRequestedAt(now);
        log.setApprovedBy(actor);
        log.setApprovedAt(now);
        log.setReason(reason);
        log.setComments(comments);
        return repository.save(log);
    }

    @Transactional
    public void resolveForReference(String referenceType, UUID referenceId, ApprovalStatus targetStatus, String comments) {
        ApprovalLog log = repository.findFirstByReferenceTypeAndReferenceIdAndStatus(
                referenceType, referenceId, ApprovalStatus.PENDING).orElse(null);
        if (log != null) {
            ApprovalLogDto oldDto = toDto(log);
            log.setStatus(targetStatus);
            log.setApprovedBy(currentActor());
            log.setApprovedAt(Instant.now());
            log.setComments(comments);
            ApprovalLog saved = repository.save(log);
            auditService.record("ApprovalLog", saved.getId().toString(), AuditAction.STATUS_CHANGE,
                    oldDto, toDto(saved), "Approval " + targetStatus + " for " + referenceType);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<ApprovalLogDto> list(ApprovalStatus status, ApprovalType type, Pageable pageable) {
        Specification<ApprovalLog> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (status != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("status"), status));
        }
        if (type != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("approvalType"), type));
        }
        return PageResponse.from(repository.findAll(spec, pageable).map(ApprovalService::toDto));
    }

    @Transactional
    public ApprovalLogDto decideStandalone(UUID id, ApprovalStatus status, String comments) {
        ApprovalLog log = repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Approval record not found"));
        if (log.getStatus() != ApprovalStatus.PENDING) {
            throw new DomainException.BusinessRuleViolationException("Approval record is already " + log.getStatus());
        }
        ApprovalLogDto oldDto = toDto(log);
        log.setStatus(status);
        log.setApprovedBy(currentActor());
        log.setApprovedAt(Instant.now());
        log.setComments(comments);
        ApprovalLog saved = repository.save(log);
        ApprovalLogDto newDto = toDto(saved);
        auditService.record("ApprovalLog", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, newDto,
                "Approval " + status);
        return newDto;
    }

    private static String currentActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() ? auth.getName() : "system";
    }

    private static ApprovalLogDto toDto(ApprovalLog log) {
        return new ApprovalLogDto(
                log.getId(), log.getApprovalType(), log.getReferenceType(), log.getReferenceId(),
                log.getStatus(), log.getRequestedBy(), log.getRequestedAt(),
                log.getApprovedBy(), log.getApprovedAt(), log.getReason(), log.getComments()
        );
    }
}
