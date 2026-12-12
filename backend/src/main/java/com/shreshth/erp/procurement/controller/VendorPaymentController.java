package com.shreshth.erp.procurement.controller;

import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.service.VendorPaymentService;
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
@Tag(name = "Payables - Vendor Payments & Ledger", description = "Vendor payments, invoice allocations, and supplier statements")
public class VendorPaymentController {

    private final VendorPaymentService service;

    public VendorPaymentController(VendorPaymentService service) {
        this.service = service;
    }

    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'PURCHASE', 'VIEWER')")
    public PageResponse<ProcurementDtos.VendorPaymentDto> listPayments(
            @PageableDefault(size = 25, sort = "paymentDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.list(pageable);
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS')")
    public ProcurementDtos.VendorPaymentDto recordPayment(@Valid @RequestBody ProcurementDtos.VendorPaymentRequest request) {
        return service.recordPayment(request);
    }

    @GetMapping("/vendors/{vendorId}/ledger")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'PURCHASE', 'VIEWER')")
    public ProcurementDtos.VendorLedgerResponse vendorLedger(@PathVariable UUID vendorId) {
        return service.getVendorLedger(vendorId);
    }
}
