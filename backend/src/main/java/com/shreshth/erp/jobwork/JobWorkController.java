package com.shreshth.erp.jobwork;

import com.shreshth.erp.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/jobwork/orders")
@Tag(name = "Job Work - Outsourced Processing", description = "Outsourced milling/processing challans, virtual location balances, and receipt reconciliation")
public class JobWorkController {

    private final JobWorkService service;

    public JobWorkController(JobWorkService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<JobWorkDtos.JobWorkOrderDto> list(
            @RequestParam(required = false) String status,
            @PageableDefault(size = 25, sort = "orderDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.list(status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public JobWorkDtos.JobWorkOrderDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION', 'PURCHASE')")
    public JobWorkDtos.JobWorkOrderDto create(@Valid @RequestBody JobWorkDtos.CreateJobWorkOrderRequest request) {
        return service.create(request);
    }

    @PostMapping("/{id}/issue")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION', 'STOREKEEPER')")
    public JobWorkDtos.JobWorkOrderDto issueMaterial(
            @PathVariable UUID id,
            @Valid @RequestBody JobWorkDtos.IssueToJobWorkerRequest request
    ) {
        return service.issueMaterial(id, request);
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION', 'STOREKEEPER')")
    public JobWorkDtos.JobWorkOrderDto receiveProcessed(
            @PathVariable UUID id,
            @Valid @RequestBody JobWorkDtos.ReceiveFromJobWorkerRequest request
    ) {
        return service.receiveProcessed(id, request);
    }
}
