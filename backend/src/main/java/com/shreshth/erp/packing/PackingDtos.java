package com.shreshth.erp.packing;

import jakarta.validation.Valid;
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

public final class PackingDtos {

    private PackingDtos() {
    }

    public record CreatePackingOrderRequest(
            @NotNull LocalDate packingDate,
            UUID productionOrderId,
            UUID sourceBatchId,
            UUID bomId,
            @NotNull UUID bulkSkuId,
            @NotNull UUID bulkWarehouseId,
            @NotNull UUID targetSkuId,
            @NotNull UUID targetWarehouseId,
            @Size(max = 80) String lineName,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal plannedBulkKg,
            @Digits(integer = 13, fraction = 2) BigDecimal mrp,
            @Size(max = 300) String remarks
    ) {}

    public record PackagingConsumableIssueRequest(
            @NotNull UUID packagingSkuId,
            @NotNull UUID warehouseId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal quantity
    ) {}

    public record IssueToPackingRequest(
            @NotNull LocalDate issueDate,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal bulkQtyKg,
            UUID specificBulkBatchId,
            @Valid List<PackagingConsumableIssueRequest> packagingMaterials
    ) {}

    public record PackagingConsumableReconcileRequest(
            @NotNull UUID issueLineId,
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal usedQty,
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal returnedQty,
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal damagedQty
    ) {}

    public record ReconcilePackingRequest(
            @NotNull LocalDate reconcileDate,
            @Min(0) int actualPackCount,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal remainingBulkKg,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal labourOverheadCost,
            LocalDate mfgDate,
            LocalDate expiryDate,
            @NotBlank @Size(max = 20) String qualityStatus,
            @Valid List<PackagingConsumableReconcileRequest> packagingReconciliation,
            @Size(max = 300) String varianceReason
    ) {}

    public record QualityReleaseRequest(
            @NotBlank @Size(max = 20) String qualityStatus,
            @Size(max = 300) String comments
    ) {}

    public record MaterialIssueDto(
            UUID id,
            UUID packagingSkuId,
            String packagingSkuCode,
            String packagingSkuName,
            UUID warehouseId,
            String warehouseCode,
            BigDecimal issuedQty,
            BigDecimal usedQty,
            BigDecimal returnedQty,
            BigDecimal damagedQty,
            BigDecimal unitCost,
            BigDecimal totalCost
    ) {}

    public record PackingOrderDto(
            UUID id,
            String packingNo,
            LocalDate packingDate,
            UUID productionOrderId,
            String productionBatchNumber,
            UUID sourceBatchId,
            String sourceBatchNumber,
            UUID bulkSkuId,
            String bulkSkuCode,
            String bulkWarehouseCode,
            UUID targetSkuId,
            String targetSkuCode,
            String targetSkuName,
            String targetWarehouseCode,
            String lineName,
            BigDecimal packWeightKg,
            BigDecimal plannedBulkKg,
            BigDecimal bulkIssuedKg,
            int expectedPackCount,
            int actualPackCount,
            BigDecimal packedEquivalentKg,
            BigDecimal remainingBulkKg,
            BigDecimal packingLossKg,
            BigDecimal lossPercent,
            boolean lossAlert,
            BigDecimal bulkCost,
            BigDecimal packagingMaterialCost,
            BigDecimal labourOverheadCost,
            BigDecimal totalPackedCost,
            BigDecimal costPerPack,
            LocalDate mfgDate,
            LocalDate expiryDate,
            BigDecimal mrp,
            String qualityStatus,
            String status,
            UUID outputBatchId,
            String outputBatchNumber,
            String varianceReason,
            String remarks,
            List<MaterialIssueDto> materialIssues
    ) {}
}
