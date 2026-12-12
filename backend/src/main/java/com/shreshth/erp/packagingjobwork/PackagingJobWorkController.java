package com.shreshth.erp.packagingjobwork;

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
@RequestMapping("/api/v1/packaging-jobwork/orders")
@Tag(name = "Packaging Job-Work - Outsourced Packing", description = "Outsourced contractor bulk + pouch challans, balances, damaged packaging, and FG receipt reconciliation")
public class PackagingJobWorkController {

    private final PackagingJobWorkService service;

    public PackagingJobWorkController(PackagingJobWorkService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<PackagingJobWorkDtos.PackagingJobWorkOrderDto> list(
            @RequestParam(required = false) String status,
            @PageableDefault(size = 25, sort = "orderDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.list(status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public PackagingJobWorkDtos.PackagingJobWorkOrderDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PACKAGING', 'PRODUCTION', 'PURCHASE')")
    public PackagingJobWorkDtos.PackagingJobWorkOrderDto create(
            @Valid @RequestBody PackagingJobWorkDtos.CreatePackagingJobWorkRequest request
    ) {
        return service.create(request);
    }

    @PostMapping("/{id}/issue")
    @PreAuthorize("hasAnyRole('ADMIN', 'PACKAGING', 'STOREKEEPER')")
    public PackagingJobWorkDtos.PackagingJobWorkOrderDto issueMaterials(
            @PathVariable UUID id,
            @Valid @RequestBody PackagingJobWorkDtos.IssuePackagingJobWorkRequest request
    ) {
        return service.issueMaterials(id, request);
    }

    @PostMapping("/{id}/receive")
    @PreAuthorize("hasAnyRole('ADMIN', 'PACKAGING', 'STOREKEEPER')")
    public PackagingJobWorkDtos.PackagingJobWorkOrderDto receiveAndReconcile(
            @PathVariable UUID id,
            @Valid @RequestBody PackagingJobWorkDtos.ReceivePackagingJobWorkRequest request
    ) {
        return service.receiveAndReconcile(id, request);
    }
}
