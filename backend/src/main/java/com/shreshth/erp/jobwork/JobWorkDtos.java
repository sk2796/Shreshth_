package com.shreshth.erp.jobwork;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class JobWorkDtos {

    private JobWorkDtos() {
    }

    public record CreateJobWorkOrderRequest(
            @NotNull LocalDate orderDate,
            LocalDate expectedReturnDate,
            @NotNull UUID jobWorkerId,
            @NotNull UUID virtualWarehouseId,
            @NotNull UUID inputSkuId,
            @NotNull UUID outputSkuId,
            UUID byproductSkuId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal plannedSendKg,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal jobWorkRatePerKg,
            @Size(max = 300) String remarks
    ) {}

    public record IssueToJobWorkerRequest(
            @NotNull LocalDate issueDate,
            @NotNull UUID fromWarehouseId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal quantityKg
    ) {}

    public record ReceiveFromJobWorkerRequest(
            @NotNull LocalDate receiptDate,
            @NotNull UUID toWarehouseId,
            UUID byproductWarehouseId,
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal outputQty,
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal returnedScrapQty,
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal rejectedQty,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal processLossQty,
            boolean reconcileFinal,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal jobWorkChargesOverride,
            @NotBlank String qualityStatus,
            LocalDate expiryDate,
            @Size(max = 300) String remarks
    ) {}

    public record IssueDto(
            UUID id, String challanNo, LocalDate issueDate, String fromWarehouseCode,
            String sourceBatchNumber, BigDecimal issuedQty, BigDecimal unitCost, BigDecimal lineCost
    ) {}

    public record ReceiptDto(
            UUID id, String receiptNo, LocalDate receiptDate, String toWarehouseCode,
            BigDecimal outputQty, BigDecimal returnedScrapQty, BigDecimal rejectedQty,
            BigDecimal processLossQty, BigDecimal jobWorkCharges, BigDecimal outputUnitCost,
            String qualityStatus, String remarks
    ) {}

    public record JobWorkOrderDto(
            UUID id, String orderNo, LocalDate orderDate, LocalDate expectedReturnDate,
            UUID jobWorkerId, String jobWorkerCode, String jobWorkerName,
            UUID virtualWarehouseId, String virtualWarehouseCode,
            UUID inputSkuId, String inputSkuCode,
            UUID outputSkuId, String outputSkuCode,
            UUID byproductSkuId, String byproductSkuCode,
            BigDecimal plannedSendKg, BigDecimal sentKg,
            BigDecimal receivedOutputKg, BigDecimal returnedScrapKg,
            BigDecimal rejectedKg, BigDecimal processLossKg,
            BigDecimal balanceAtJobWorkerKg,
            BigDecimal jobWorkRatePerKg, BigDecimal totalCharges,
            String status, String remarks,
            List<IssueDto> issues, List<ReceiptDto> receipts
    ) {}
}
