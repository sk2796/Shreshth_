package com.shreshth.erp.sales.controller;

import com.shreshth.erp.approvals.ApprovalService;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.sales.dto.SalesDtos;
import com.shreshth.erp.sales.service.DeliveryChallanService;
import com.shreshth.erp.sales.service.SalesInvoicePdfService;
import com.shreshth.erp.sales.service.SalesInvoiceService;
import com.shreshth.erp.sales.service.SalesOrderService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sales")
@Tag(name = "Sales, Dispatch & GST Invoicing", description = "Quotations, sales orders with credit control, FEFO delivery challans, GST tax invoices, and PDF export")
public class SalesController {

    private final SalesOrderService orderService;
    private final DeliveryChallanService challanService;
    private final SalesInvoiceService invoiceService;
    private final SalesInvoicePdfService pdfService;

    public SalesController(
            SalesOrderService orderService,
            DeliveryChallanService challanService,
            SalesInvoiceService invoiceService,
            SalesInvoicePdfService pdfService
    ) {
        this.orderService = orderService;
        this.challanService = challanService;
        this.invoiceService = invoiceService;
        this.pdfService = pdfService;
    }

    @GetMapping("/quotations")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<SalesDtos.QuotationDto> listQuotations(
            @PageableDefault(size = 25, sort = "quoteDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return orderService.listQuotations(pageable);
    }

    @PostMapping("/quotations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES')")
    public SalesDtos.QuotationDto createQuotation(@Valid @RequestBody SalesDtos.CreateQuotationRequest request) {
        return orderService.createQuotation(request);
    }

    @GetMapping("/orders")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<SalesDtos.SalesOrderDto> listOrders(
            @RequestParam(required = false) String status,
            @PageableDefault(size = 25, sort = "orderDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return orderService.listOrders(status, pageable);
    }

    @GetMapping("/orders/{id}")
    @PreAuthorize("isAuthenticated()")
    public SalesDtos.SalesOrderDto getOrder(@PathVariable UUID id) {
        return orderService.getOrder(id);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES')")
    public SalesDtos.SalesOrderDto createOrder(@Valid @RequestBody SalesDtos.CreateSalesOrderRequest request) {
        return orderService.createOrder(request);
    }

    @PostMapping("/orders/{id}/approve-credit")
    @PreAuthorize("hasRole('ADMIN')")
    public SalesDtos.SalesOrderDto approveCreditOverride(
            @PathVariable UUID id,
            @RequestBody(required = false) ApprovalService.DecisionRequest req
    ) {
        return orderService.approveCreditOverride(id, req != null ? req.comments() : null);
    }

    @GetMapping("/challans")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<SalesDtos.DeliveryChallanDto> listChallans(
            @PageableDefault(size = 25, sort = "dispatchDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return challanService.list(pageable);
    }

    @PostMapping("/challans")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'DISPATCH', 'SALES', 'STOREKEEPER')")
    public SalesDtos.DeliveryChallanDto dispatch(@Valid @RequestBody SalesDtos.CreateDeliveryChallanRequest request) {
        return challanService.dispatch(request);
    }

    @GetMapping("/invoices")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<SalesDtos.SalesInvoiceDto> listInvoices(
            @PageableDefault(size = 25, sort = "invoiceDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return invoiceService.list(pageable);
    }

    @PostMapping("/invoices")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES', 'ACCOUNTS')")
    public SalesDtos.SalesInvoiceDto createInvoice(@Valid @RequestBody SalesDtos.CreateSalesInvoiceRequest request) {
        return invoiceService.createAndPost(request);
    }

    @GetMapping(value = "/invoices/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> downloadInvoicePdf(@PathVariable UUID id) {
        var inv = invoiceService.getEntity(id);
        byte[] pdf = pdfService.renderTaxInvoicePdf(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.inline().filename(inv.getInvoiceNo() + ".pdf").build());
        return ResponseEntity.ok().headers(headers).contentType(MediaType.APPLICATION_PDF).body(pdf);
    }
}
