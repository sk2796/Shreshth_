package com.shreshth.erp.procurement.controller;

import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.service.PurchaseInvoiceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/procurement")
@Tag(name = "Procurement - Invoices & Returns", description = "Purchase invoices with GST accounting, purchase returns, and discrepancy reports")
public class PurchaseInvoiceController {

    private final PurchaseInvoiceService service;

    public PurchaseInvoiceController(PurchaseInvoiceService service) {
        this.service = service;
    }

    @GetMapping("/invoices")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ProcurementDtos.PurchaseInvoiceDto> listInvoices(
            @PageableDefault(size = 25, sort = "invoiceDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.listInvoices(pageable);
    }

    @PostMapping("/invoices")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE', 'ACCOUNTS')")
    public ProcurementDtos.PurchaseInvoiceDto createInvoice(@Valid @RequestBody ProcurementDtos.PurchaseInvoiceRequest request) {
        return service.createAndPostInvoice(request);
    }

    @GetMapping("/returns")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<ProcurementDtos.PurchaseReturnDto> listReturns(
            @PageableDefault(size = 25, sort = "returnDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.listReturns(pageable);
    }

    @PostMapping("/returns")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE', 'STOREKEEPER', 'ACCOUNTS')")
    public ProcurementDtos.PurchaseReturnDto createReturn(@Valid @RequestBody ProcurementDtos.PurchaseReturnRequest request) {
        return service.createReturn(request);
    }

    @GetMapping("/discrepancies")
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE', 'ACCOUNTS', 'STOREKEEPER', 'VIEWER')")
    public ProcurementDtos.ProcurementDiscrepancyResponse discrepancies() {
        return service.getDiscrepancies();
    }
}
