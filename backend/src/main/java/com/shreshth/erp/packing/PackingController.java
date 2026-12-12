package com.shreshth.erp.packing;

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
@RequestMapping("/api/v1/packing/orders")
@Tag(name = "Packing - In-House Packaging", description = "Convert bulk flour/besan/masala into packed FG retail SKUs with material & loss reconciliation")
public class PackingController {

    private final PackingService service;

    public PackingController(PackingService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<PackingDtos.PackingOrderDto> list(
            @RequestParam(required = false) String status,
            @PageableDefault(size = 25, sort = "packingDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.list(status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public PackingDtos.PackingOrderDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PACKAGING', 'PRODUCTION')")
    public PackingDtos.PackingOrderDto create(@Valid @RequestBody PackingDtos.CreatePackingOrderRequest request) {
        return service.create(request);
    }

    @PostMapping("/{id}/issue")
    @PreAuthorize("hasAnyRole('ADMIN', 'PACKAGING', 'STOREKEEPER')")
    public PackingDtos.PackingOrderDto issueMaterials(
            @PathVariable UUID id,
            @Valid @RequestBody PackingDtos.IssueToPackingRequest request
    ) {
        return service.issueMaterials(id, request);
    }

    @PostMapping("/{id}/reconcile")
    @PreAuthorize("hasAnyRole('ADMIN', 'PACKAGING', 'PRODUCTION')")
    public PackingDtos.PackingOrderDto reconcile(
            @PathVariable UUID id,
            @Valid @RequestBody PackingDtos.ReconcilePackingRequest request
    ) {
        return service.reconcile(id, request);
    }

    @PostMapping("/{id}/release")
    @PreAuthorize("hasAnyRole('ADMIN', 'PACKAGING')")
    public PackingDtos.PackingOrderDto releaseQuality(
            @PathVariable UUID id,
            @Valid @RequestBody PackingDtos.QualityReleaseRequest request
    ) {
        return service.releaseQuality(id, request);
    }
}
