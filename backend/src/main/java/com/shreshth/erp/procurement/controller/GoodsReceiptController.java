package com.shreshth.erp.procurement.controller;

import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.service.GoodsReceiptService;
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
@RequestMapping("/api/v1/procurement/grns")
@Tag(name = "Procurement - GRN & Incoming QC", description = "Goods receipt notes, weighbridge weights, moisture QC, and batch creation")
public class GoodsReceiptController {

    private final GoodsReceiptService service;

    public GoodsReceiptController(GoodsReceiptService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ProcurementDtos.GrnDto> list(
            @PageableDefault(size = 25, sort = "receiptDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.list(pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ProcurementDtos.GrnDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE', 'STOREKEEPER')")
    public ProcurementDtos.GrnDto create(@Valid @RequestBody ProcurementDtos.GrnRequest request) {
        return service.create(request);
    }

    @PostMapping("/{id}/post")
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE', 'STOREKEEPER')")
    public ProcurementDtos.GrnDto postAndInspect(
            @PathVariable UUID id,
            @Valid @RequestBody ProcurementDtos.GrnPostQcRequest request
    ) {
        return service.postAndInspect(id, request);
    }
}
