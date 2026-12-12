package com.shreshth.erp.production;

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
@RequestMapping("/api/v1/production/orders")
@Tag(name = "Production - In-House Milling", description = "Milling batches, FIFO raw issue, mass-balance yield & wastage, QC, and closed-batch adjustments")
public class ProductionController {

    private final ProductionService service;

    public ProductionController(ProductionService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ProductionDtos.ProductionOrderDto> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean yieldAlert,
            @PageableDefault(size = 25, sort = "productionDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.list(status, yieldAlert, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ProductionDtos.ProductionOrderDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION')")
    public ProductionDtos.ProductionOrderDto create(@Valid @RequestBody ProductionDtos.CreateProductionOrderRequest request) {
        return service.createOrder(request);
    }

    @PostMapping("/{id}/issue")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION', 'STOREKEEPER')")
    public ProductionDtos.ProductionOrderDto issueMaterials(
            @PathVariable UUID id,
            @Valid @RequestBody ProductionDtos.IssueMaterialRequest request
    ) {
        return service.issueMaterials(id, request);
    }

    @PostMapping("/{id}/qc")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION')")
    public ProductionDtos.ProductionOrderDto recordQc(
            @PathVariable UUID id,
            @Valid @RequestBody ProductionDtos.QualityCheckRequest request
    ) {
        return service.recordQualityCheck(id, request);
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION')")
    public ProductionDtos.ProductionOrderDto closeBatch(
            @PathVariable UUID id,
            @Valid @RequestBody ProductionDtos.CloseBatchRequest request
    ) {
        return service.closeBatch(id, request);
    }

    @PostMapping("/{id}/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION')")
    public ProductionDtos.ProductionOrderDto adjustClosedBatch(
            @PathVariable UUID id,
            @Valid @RequestBody ProductionDtos.ProductionAdjustmentRequest request
    ) {
        return service.adjustClosedBatch(id, request);
    }
}
