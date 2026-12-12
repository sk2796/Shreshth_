package com.shreshth.erp.approvals;

import com.shreshth.erp.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/approvals")
@Tag(name = "Approvals", description = "Approval audit queue for overrides, adjustments, and rate variances")
public class ApprovalController {

    private final ApprovalService service;

    public ApprovalController(ApprovalService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'VIEWER')")
    public PageResponse<ApprovalService.ApprovalLogDto> list(
            @RequestParam(required = false) ApprovalStatus status,
            @RequestParam(required = false) ApprovalType type,
            @PageableDefault(size = 25, sort = "requestedAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.list(status, type, pageable);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ApprovalService.ApprovalLogDto approve(
            @PathVariable UUID id,
            @RequestBody(required = false) ApprovalService.DecisionRequest req
    ) {
        return service.decideStandalone(id, ApprovalStatus.APPROVED, req != null ? req.comments() : null);
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ApprovalService.ApprovalLogDto reject(
            @PathVariable UUID id,
            @RequestBody(required = false) ApprovalService.DecisionRequest req
    ) {
        return service.decideStandalone(id, ApprovalStatus.REJECTED, req != null ? req.comments() : null);
    }
}
