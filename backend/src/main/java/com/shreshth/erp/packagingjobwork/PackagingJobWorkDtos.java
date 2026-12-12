package com.shreshth.erp.packagingjobwork;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class PackagingJobWorkDtos {

    private PackagingJobWorkDtos() {
    }

    public record CreatePackagingJobWorkRequest(
            @NotNull LocalDate orderDate,
            LocalDate expectedReturnDate,
            @NotNull UUID contractorId,
            @NotNull UUID virtualWarehouseId,
            @NotNull UUID bulkSkuId,
            @NotNull UUID targetSkuId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal plannedBulkKg,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal ratePerPack,
            @Size(max = 300) String remarks
    ) {}

    public record IssuePackagingJobWorkRequest(
            @NotNull LocalDate issueDate,
            @NotNull UUID bulkFromWarehouseId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal bulkQtyKg,
            UUID packagingSkuId,
            UUID packagingFromWarehouseId,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal packagingUnits
    ) {}

    public record ReceivePackagingJobWorkRequest(
            @NotNull LocalDate receiptDate,
            @NotNull UUID fgWarehouseId,
            UUID bulkReturnWarehouseId,
            UUID packagingReturnWarehouseId,
            UUID packagingSkuId,
            @Min(0) int packsReceived,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal returnedBulkKg,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal returnedPkgQty,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal damagedPkgQty,
            boolean reconcileFinal,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal jobWorkChargesOverride,
            LocalDate mfgDate,
            LocalDate expiryDate,
            @NotBlank @Size(max = 20) String qualityStatus,
            @Size(max = 300) String remarks
    ) {}

    public record IssueDto(
            UUID id,
            String challanNo,
            LocalDate issueDate,
            String materialType,
            String fromWarehouseCode,
            String sourceBatchNumber,
            String skuCode,
            BigDecimal issuedQty,
            BigDecimal unitCost,
            BigDecimal lineCost
    ) {}

    public record ReceiptDto(
            UUID id,
            String receiptNo,
            LocalDate receiptDate,
            String fgWarehouseCode,
            int packsReceived,
            BigDecimal equivalentKg,
            BigDecimal returnedBulkKg,
            BigDecimal returnedPkgQty,
            BigDecimal damagedPkgQty,
            BigDecimal processLossKg,
            BigDecimal jobWorkCharges,
            BigDecimal costPerPack,
            String qualityStatus,
            UUID outputBatchId,
            String remarks
    ) {}

    public record PackagingJobWorkOrderDto(
            UUID id,
            String orderNo,
            LocalDate orderDate,
            LocalDate expectedReturnDate,
            UUID contractorId,
            String contractorCode,
            String contractorName,
            UUID virtualWarehouseId,
            String virtualWarehouseCode,
            UUID bulkSkuId,
            String bulkSkuCode,
            UUID targetSkuId,
            String targetSkuCode,
            String targetSkuName,
            BigDecimal packWeightKg,
            BigDecimal plannedBulkKg,
            BigDecimal bulkSentKg,
            BigDecimal packagingSentUnits,
            int receivedPackCount,
            BigDecimal receivedEquivalentKg,
            BigDecimal returnedBulkKg,
            BigDecimal returnedPkgUnits,
            BigDecimal damagedPkgUnits,
            BigDecimal processLossKg,
            BigDecimal bulkBalanceAtContractorKg,
            BigDecimal packagingBalanceAtContractorUnits,
            BigDecimal ratePerPack,
            BigDecimal totalCharges,
            String status,
            String remarks,
            List<IssueDto> issues,
            List<ReceiptDto> receipts
    ) {}
}
