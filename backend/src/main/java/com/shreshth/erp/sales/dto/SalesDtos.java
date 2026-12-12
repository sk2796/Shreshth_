package com.shreshth.erp.sales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class SalesDtos {

    private SalesDtos() {
    }

    public record SalesLineRequest(
            @NotNull UUID skuId,
            @Min(1) int packs,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal unitRate,
            @DecimalMin("0.000") @Digits(integer = 3, fraction = 3) BigDecimal discountPct,
            UUID taxRateId
    ) {}

    public record CreateQuotationRequest(
            @NotNull LocalDate quoteDate,
            LocalDate validUntil,
            @NotNull UUID customerId,
            UUID priceListId,
            @Size(max = 300) String remarks,
            @NotEmpty @Valid List<SalesLineRequest> lines
    ) {}

    public record QuotationLineDto(
            UUID id, UUID skuId, String skuCode, String skuName,
            int quantityPacks, BigDecimal unitRate, BigDecimal discountPct,
            UUID taxRateId, String taxRateCode, BigDecimal taxableAmount, BigDecimal taxAmount, BigDecimal lineTotal
    ) {}

    public record QuotationDto(
            UUID id, String quoteNo, LocalDate quoteDate, LocalDate validUntil,
            UUID customerId, String customerCode, String customerName,
            UUID priceListId, BigDecimal subtotal, BigDecimal discountAmount,
            BigDecimal taxAmount, BigDecimal totalAmount, String status, String remarks,
            List<QuotationLineDto> lines
    ) {}

    public record CreateSalesOrderRequest(
            @NotNull LocalDate orderDate,
            LocalDate expectedDispatchDate,
            @NotNull UUID customerId,
            UUID quotationId,
            UUID priceListId,
            @NotNull UUID warehouseId,
            @Size(max = 300) String remarks,
            @NotEmpty @Valid List<SalesLineRequest> lines
    ) {}

    public record SalesOrderLineDto(
            UUID id, UUID skuId, String skuCode, String skuName,
            int orderedPacks, int dispatchedPacks, int invoicedPacks,
            BigDecimal unitRate, BigDecimal discountPct, UUID taxRateId, String taxRateCode,
            BigDecimal taxableAmount, BigDecimal taxAmount, BigDecimal lineTotal
    ) {}

    public record SalesOrderDto(
            UUID id, String orderNo, LocalDate orderDate, LocalDate expectedDispatchDate,
            UUID customerId, String customerCode, String customerName,
            UUID warehouseId, String warehouseCode,
            BigDecimal subtotal, BigDecimal discountAmount, BigDecimal taxAmount, BigDecimal totalAmount,
            boolean creditOverridePending, boolean creditOverrideApproved, boolean discountOverridePending,
            String status, String remarks, List<SalesOrderLineDto> lines
    ) {}

    public record DispatchLineRequest(
            UUID salesOrderLineId,
            @NotNull UUID skuId,
            @Min(1) int packs
    ) {}

    public record CreateDeliveryChallanRequest(
            @NotNull LocalDate dispatchDate,
            @NotNull UUID customerId,
            UUID salesOrderId,
            @NotNull UUID warehouseId,
            @Size(max = 30) String vehicleNo,
            @Size(max = 120) String transporterName,
            @Size(max = 50) String lrNo,
            @Size(max = 40) String ewayBillNo,
            @Size(max = 300) String remarks,
            @NotEmpty @Valid List<DispatchLineRequest> lines
    ) {}

    public record DeliveryChallanLineDto(
            UUID id, UUID skuId, String skuCode, String skuName,
            UUID batchId, String batchNumber, int dispatchedPacks, BigDecimal dispatchedQtyKg,
            BigDecimal unitCostPerKg, BigDecimal cogsAmount
    ) {}

    public record DeliveryChallanDto(
            UUID id, String challanNo, LocalDate dispatchDate,
            UUID customerId, String customerCode, String customerName,
            UUID salesOrderId, String salesOrderNo, UUID warehouseId, String warehouseCode,
            String vehicleNo, String transporterName, String lrNo, String ewayBillNo,
            BigDecimal totalCogs, String status, String remarks, List<DeliveryChallanLineDto> lines
    ) {}

    public record SalesInvoiceLineRequest(
            @NotNull UUID skuId,
            @Size(max = 60) String batchNumber,
            @Min(1) int packs,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal unitRate,
            @DecimalMin("0.000") @Digits(integer = 3, fraction = 3) BigDecimal discountPct,
            UUID taxRateId
    ) {}

    public record CreateSalesInvoiceRequest(
            @NotNull LocalDate invoiceDate,
            LocalDate dueDate,
            @NotNull UUID customerId,
            UUID salesOrderId,
            UUID challanId,
            @Size(max = 300) String remarks,
            @Valid List<SalesInvoiceLineRequest> lines
    ) {}

    public record SalesInvoiceLineDto(
            UUID id, UUID skuId, String skuCode, String skuName, String batchNumber, String hsnCode,
            int packs, BigDecimal weightKg, BigDecimal unitRate, BigDecimal discountPct,
            BigDecimal discountAmount, BigDecimal taxableAmount,
            UUID taxRateId, String taxRateCode,
            BigDecimal cgstAmount, BigDecimal sgstAmount, BigDecimal igstAmount, BigDecimal lineTotal
    ) {}

    public record SalesInvoiceDto(
            UUID id, String invoiceNo, LocalDate invoiceDate, LocalDate dueDate,
            UUID customerId, String customerCode, String customerName, String customerGstin,
            UUID salesOrderId, UUID challanId, String challanNo,
            boolean interState, String placeOfSupply,
            BigDecimal subtotal, BigDecimal discountAmount, BigDecimal taxableAmount,
            BigDecimal cgstAmount, BigDecimal sgstAmount, BigDecimal igstAmount,
            BigDecimal roundOff, BigDecimal totalAmount, BigDecimal paidAmount,
            BigDecimal creditedAmount, BigDecimal outstandingAmount,
            String status, String remarks, List<SalesInvoiceLineDto> lines
    ) {}

    public record CreditNoteLineRequest(
            @NotNull UUID skuId,
            UUID warehouseId,
            @NotBlank @Size(max = 20) String conditionStatus,
            @Min(1) int packs,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal unitRate,
            UUID taxRateId
    ) {}

    public record CreateCreditNoteRequest(
            @NotNull LocalDate noteDate,
            @NotNull UUID customerId,
            UUID salesInvoiceId,
            @NotBlank @Size(max = 300) String reason,
            @NotEmpty @Valid List<CreditNoteLineRequest> lines
    ) {}

    public record CreditNoteDto(
            UUID id, String creditNoteNo, LocalDate noteDate,
            UUID customerId, String customerCode, String customerName,
            UUID salesInvoiceId, String invoiceNo, String reason,
            BigDecimal taxableAmount, BigDecimal cgstAmount, BigDecimal sgstAmount, BigDecimal igstAmount,
            BigDecimal totalAmount
    ) {}

    public record ReceiptAllocationRequest(
            @NotNull UUID salesInvoiceId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal allocatedAmount
    ) {}

    public record CustomerReceiptRequest(
            @NotNull LocalDate receiptDate,
            @NotNull UUID customerId,
            @NotBlank @Size(max = 20) String paymentMode,
            UUID bankAccountId,
            @Size(max = 80) String referenceNo,
            @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal amount,
            boolean autoAllocateFifo,
            @Size(max = 300) String remarks,
            @Valid List<ReceiptAllocationRequest> allocations
    ) {}

    public record CustomerReceiptDto(
            UUID id, String receiptNo, LocalDate receiptDate,
            UUID customerId, String customerCode, String customerName,
            String paymentMode, String referenceNo,
            BigDecimal amount, BigDecimal unallocatedAmount, String remarks
    ) {}

    public record CustomerLedgerRow(
            LocalDate date,
            String docType,
            String docNo,
            String description,
            BigDecimal debit,
            BigDecimal credit,
            BigDecimal balance
    ) {}

    public record CustomerLedgerDto(
            UUID customerId,
            String customerCode,
            String customerName,
            BigDecimal creditLimit,
            BigDecimal openingBalance,
            BigDecimal totalInvoiced,
            BigDecimal totalCredited,
            BigDecimal totalReceived,
            BigDecimal currentOutstanding,
            List<CustomerLedgerRow> entries
    ) {}

    public record AgeingBucketRow(
            UUID customerId,
            String customerCode,
            String customerName,
            BigDecimal currentNotDue,
            BigDecimal days1To30,
            BigDecimal days31To60,
            BigDecimal days61To90,
            BigDecimal daysOver90,
            BigDecimal totalOutstanding
    ) {}
}
