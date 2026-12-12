package com.shreshth.erp.sales.controller;

import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.sales.dto.SalesDtos;
import com.shreshth.erp.sales.service.ReceivablesService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sales")
@Tag(name = "Receivables & Credit Notes", description = "Customer collections, bill allocations, sales returns/credit notes, customer ledger, and ageing")
public class ReceivablesController {

    private final ReceivablesService service;

    public ReceivablesController(ReceivablesService service) {
        this.service = service;
    }

    @GetMapping("/credit-notes")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<SalesDtos.CreditNoteDto> listCreditNotes(
            @PageableDefault(size = 25, sort = "noteDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.listCreditNotes(pageable);
    }

    @PostMapping("/credit-notes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES', 'ACCOUNTS')")
    public SalesDtos.CreditNoteDto createCreditNote(@Valid @RequestBody SalesDtos.CreateCreditNoteRequest request) {
        return service.createCreditNote(request);
    }

    @GetMapping("/receipts")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<SalesDtos.CustomerReceiptDto> listReceipts(
            @PageableDefault(size = 25, sort = "receiptDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.listReceipts(pageable);
    }

    @PostMapping("/receipts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'SALES')")
    public SalesDtos.CustomerReceiptDto recordReceipt(@Valid @RequestBody SalesDtos.CustomerReceiptRequest request) {
        return service.recordReceipt(request);
    }

    @GetMapping("/customers/{customerId}/ledger")
    @PreAuthorize("isAuthenticated()")
    public SalesDtos.CustomerLedgerDto customerLedger(@PathVariable UUID customerId) {
        return service.getCustomerLedger(customerId);
    }

    @GetMapping("/receivables/ageing")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'SALES', 'VIEWER')")
    public List<SalesDtos.AgeingBucketRow> receivablesAgeing() {
        return service.getReceivablesAgeing();
    }
}
