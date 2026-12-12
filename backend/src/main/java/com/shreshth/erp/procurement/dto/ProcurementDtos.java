package com.shreshth.erp.procurement.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ProcurementDtos {

    private ProcurementDtos() {
    }

    // Purchase Indent
    public record IndentLineRequest(
            @NotNull UUID skuId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal requestedQty,
            @Size(max = 250) String remarks
    ) {}

    public record IndentRequest(
            @NotNull LocalDate indentDate,
            LocalDate requiredBy,
            @NotBlank @Size(max = 60) String department,
            @Size(max = 300) String remarks,
            @NotEmpty @Valid List<IndentLineRequest> lines
    ) {}

    public record IndentLineDto(
            UUID id, UUID skuId, String skuCode, String skuName,
            BigDecimal requestedQty, BigDecimal orderedQty, String remarks
    ) {}

    public record IndentDto(
            UUID id, String indentNo, LocalDate indentDate, LocalDate requiredBy,
            String department, String status, String remarks, List<IndentLineDto> lines
    ) {}

    // Purchase Order
    public record PoLineRequest(
            @NotNull UUID skuId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal orderedQty,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal unitRate,
            @NotNull UUID taxRateId
    ) {}

    public record PoRequest(
            @NotNull LocalDate poDate,
            LocalDate expectedDate,
            @NotNull UUID vendorId,
            @NotNull UUID warehouseId,
            UUID indentId,
            @Size(max = 300) String remarks,
            @NotEmpty @Valid List<PoLineRequest> lines
    ) {}

    public record PoLineDto(
            UUID id, UUID skuId, String skuCode, String skuName,
            BigDecimal orderedQty, BigDecimal receivedQty, BigDecimal unitRate,
            UUID taxRateId, String taxRateCode, BigDecimal lineAmount
    ) {}

    public record PoDto(
            UUID id, String poNo, LocalDate poDate, LocalDate expectedDate,
            UUID vendorId, String vendorCode, String vendorName,
            UUID warehouseId, String warehouseCode, UUID indentId,
            String status, String approvedBy, Instant approvedAt,
            BigDecimal totalAmount, String remarks, List<PoLineDto> lines
    ) {}

    // Goods Receipt Note (GRN) + Incoming QC
    public record GrnLineRequest(
            UUID poLineId,
            @NotNull UUID skuId,
            @Min(0) Integer bagCount,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal grossWeightKg,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal tareWeightKg,
            @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal receivedQty,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal rejectedQty,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal unitRate,
            @DecimalMin("0.000") @DecimalMax("100.000") @Digits(integer = 3, fraction = 3) BigDecimal moisturePercent,
            @DecimalMin("0.000") @DecimalMax("100.000") @Digits(integer = 3, fraction = 3) BigDecimal foreignMatterPercent,
            @Size(max = 60) String batchNumber,
            LocalDate expiryDate
    ) {}

    public record GrnRequest(
            @NotNull LocalDate receiptDate,
            @NotNull UUID vendorId,
            UUID poId,
            @NotNull UUID warehouseId,
            UUID storageLocationId,
            @Size(max = 30) String vehicleNo,
            @Size(max = 50) String weighbridgeSlipNo,
            @Size(max = 300) String remarks,
            @NotEmpty @Valid List<GrnLineRequest> lines
    ) {}

    public record GrnPostQcRequest(
            @NotBlank String qcStatus,
            @Size(max = 300) String qcRemarks
    ) {}

    public record GrnLineDto(
            UUID id, UUID poLineId, UUID skuId, String skuCode, String skuName,
            Integer bagCount, BigDecimal grossWeightKg, BigDecimal tareWeightKg,
            BigDecimal receivedQty, BigDecimal acceptedQty, BigDecimal rejectedQty,
            BigDecimal invoicedQty, BigDecimal unitRate,
            BigDecimal moisturePercent, BigDecimal foreignMatterPercent,
            String batchNumber, LocalDate expiryDate, String qcLineStatus
    ) {}

    public record GrnDto(
            UUID id, String grnNo, LocalDate receiptDate,
            UUID vendorId, String vendorCode, String vendorName,
            UUID poId, String poNo,
            UUID warehouseId, String warehouseCode,
            UUID storageLocationId, String storageLocationCode,
            String vehicleNo, String weighbridgeSlipNo,
            String status, String qcStatus, String qcCheckedBy, Instant qcCheckedAt,
            String qcRemarks, String remarks, List<GrnLineDto> lines
    ) {}

    // Purchase Invoice
    public record PurchaseInvoiceLineRequest(
            UUID grnLineId,
            @NotNull UUID skuId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal quantity,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal rate,
            @NotNull UUID taxRateId
    ) {}

    public record PurchaseInvoiceRequest(
            @NotBlank @Size(max = 60) String vendorInvoiceNo,
            @NotNull LocalDate invoiceDate,
            LocalDate dueDate,
            @NotNull UUID vendorId,
            UUID poId,
            UUID grnId,
            boolean interState,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal freightAmount,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal otherCharges,
            @NotEmpty @Valid List<PurchaseInvoiceLineRequest> lines
    ) {}

    public record PurchaseInvoiceLineDto(
            UUID id, UUID grnLineId, UUID skuId, String skuCode, String skuName,
            BigDecimal quantity, BigDecimal rate, BigDecimal taxableAmount,
            UUID taxRateId, String taxRateCode,
            BigDecimal cgstAmount, BigDecimal sgstAmount, BigDecimal igstAmount, BigDecimal lineTotal
    ) {}

    public record PurchaseInvoiceDto(
            UUID id, String invoiceNo, String vendorInvoiceNo, LocalDate invoiceDate, LocalDate dueDate,
            UUID vendorId, String vendorCode, String vendorName,
            UUID poId, UUID grnId, boolean interState,
            BigDecimal taxableAmount, BigDecimal cgstAmount, BigDecimal sgstAmount, BigDecimal igstAmount,
            BigDecimal freightAmount, BigDecimal otherCharges,
            BigDecimal totalAmount, BigDecimal paidAmount, BigDecimal outstandingAmount,
            String status, boolean hasRateDiscrepancy, UUID journalEntryId,
            List<PurchaseInvoiceLineDto> lines
    ) {}

    // Purchase Return
    public record PurchaseReturnLineRequest(
            @NotNull UUID batchId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal quantity,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal unitRate,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal taxAmount
    ) {}

    public record PurchaseReturnRequest(
            @NotNull LocalDate returnDate,
            @NotNull UUID vendorId,
            UUID purchaseInvoiceId,
            @NotNull UUID warehouseId,
            @NotBlank @Size(max = 300) String reason,
            @NotEmpty @Valid List<PurchaseReturnLineRequest> lines
    ) {}

    public record PurchaseReturnDto(
            UUID id, String returnNo, LocalDate returnDate,
            UUID vendorId, String vendorName, UUID purchaseInvoiceId,
            UUID warehouseId, String warehouseCode,
            BigDecimal totalAmount, String reason, UUID journalEntryId
    ) {}

    // Vendor Payments & Ledger
    public record PaymentAllocationRequest(
            @NotNull UUID purchaseInvoiceId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal allocatedAmount
    ) {}

    public record VendorPaymentRequest(
            @NotNull LocalDate paymentDate,
            @NotNull UUID vendorId,
            @NotBlank String paymentMode,
            UUID bankAccountId,
            @Size(max = 80) String referenceNo,
            @NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal amount,
            @Size(max = 300) String remarks,
            @Valid List<PaymentAllocationRequest> allocations
    ) {}

    public record VendorPaymentDto(
            UUID id, String paymentNo, LocalDate paymentDate,
            UUID vendorId, String vendorCode, String vendorName,
            String paymentMode, UUID bankAccountId, String bankAccountName,
            String referenceNo, BigDecimal amount, BigDecimal unallocatedAmount,
            String remarks, UUID journalEntryId
    ) {}

    public record VendorLedgerEntryDto(
            LocalDate date,
            String documentNo,
            String type,
            BigDecimal creditAmount,
            BigDecimal debitAmount,
            BigDecimal runningBalance,
            String remarks
    ) {}

    public record VendorLedgerResponse(
            UUID vendorId,
            String vendorCode,
            String vendorName,
            BigDecimal openingBalance,
            BigDecimal totalBilled,
            BigDecimal totalReturns,
            BigDecimal totalPaid,
            BigDecimal currentPayable,
            List<VendorLedgerEntryDto> entries
    ) {}

    public record ProcurementDiscrepancyResponse(
            List<PoPendingReceiptDto> pendingReceipts,
            List<GrnPendingInvoiceDto> pendingInvoices,
            List<PurchaseInvoiceDto> rateVarianceInvoices
    ) {}

    public record PoPendingReceiptDto(
            UUID poId, String poNo, LocalDate poDate, String vendorName,
            String skuCode, BigDecimal orderedQty, BigDecimal receivedQty, BigDecimal pendingQty
    ) {}

    public record GrnPendingInvoiceDto(
            UUID grnId, String grnNo, LocalDate receiptDate, String vendorName,
            String skuCode, BigDecimal acceptedQty, BigDecimal invoicedQty, BigDecimal pendingQty
    ) {}
}
