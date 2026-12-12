package com.shreshth.erp.procurement.controller;

import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.service.ProcurementOrderService;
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
@RequestMapping("/api/v1/procurement")
@Tag(name = "Procurement - Indents & Orders", description = "Purchase indents and purchase orders")
public class PurchaseOrderController {

    private final ProcurementOrderService service;

    public PurchaseOrderController(ProcurementOrderService service) {
        this.service = service;
    }

    @GetMapping("/indents")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ProcurementDtos.IndentDto> listIndents(
            @PageableDefault(size = 25, sort = "indentDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.listIndents(pageable);
    }

    @PostMapping("/indents")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE', 'PRODUCTION', 'STOREKEEPER')")
    public ProcurementDtos.IndentDto createIndent(@Valid @RequestBody ProcurementDtos.IndentRequest request) {
        return service.createIndent(request);
    }

    @GetMapping("/orders")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ProcurementDtos.PoDto> listOrders(
            @PageableDefault(size = 25, sort = "poDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.listOrders(pageable);
    }

    @GetMapping("/orders/{id}")
    @PreAuthorize("isAuthenticated()")
    public ProcurementDtos.PoDto getOrder(@PathVariable UUID id) {
        return service.getOrder(id);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE')")
    public ProcurementDtos.PoDto createOrder(@Valid @RequestBody ProcurementDtos.PoRequest request) {
        return service.createOrder(request);
    }

    @PostMapping("/orders/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE')")
    public ProcurementDtos.PoDto approveOrder(@PathVariable UUID id) {
        return service.approveOrder(id);
    }
}
