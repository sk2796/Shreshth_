package com.shreshth.erp.inventory;

import com.shreshth.erp.approvals.ApprovalStatus;
import com.shreshth.erp.masters.entity.ItemType;
import com.shreshth.erp.masters.entity.WarehouseType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record StockBatchDto(
            UUID id,
            String batchNumber,
            UUID skuId,
            String skuCode,
            String skuName,
            UUID warehouseId,
            String warehouseCode,
            String warehouseName,
            UUID storageLocationId,
            String storageLocationCode,
            ItemType itemType,
            String sourceType,
            UUID sourceId,
            LocalDate receivedDate,
            LocalDate mfgDate,
            LocalDate expiryDate,
            BigDecimal initialQty,
            BigDecimal remainingQty,
            int packCount,
            int remainingPackCount,
            BigDecimal unitCost,
            BigDecimal moisturePercent,
            QualityStatus qualityStatus,
            BatchStatus status
    ) {}

    public record StockTransactionDto(
            UUID id,
            String txNo,
            LocalDate txDate,
            StockTxType txType,
            UUID skuId,
            String skuCode,
            String skuName,
            UUID batchId,
            String batchNumber,
            UUID warehouseId,
            String warehouseCode,
            BigDecimal inwardQty,
            BigDecimal outwardQty,
            BigDecimal balanceAfter,
            BigDecimal unitCost,
            BigDecimal totalValue,
            String referenceType,
            UUID referenceId,
            String remarks,
            Instant createdAt
    ) {}

    public record StockSummaryRow(
            UUID skuId,
            String skuCode,
            String skuName,
            ItemType itemType,
            UUID warehouseId,
            String warehouseCode,
            String warehouseName,
            WarehouseType warehouseType,
            BigDecimal onHandQty,
            long onHandPacks,
            BigDecimal stockValue,
            BigDecimal reorderLevelQty,
            boolean belowReorder
    ) {}

    public record StockTransferRequest(
            @NotNull LocalDate transferDate,
            @NotNull UUID sourceBatchId,
            @NotNull UUID toWarehouseId,
            UUID toLocationId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal quantity,
            @Size(max = 300) String remarks
    ) {}

    public record StockTransferDto(
            UUID id,
            String transferNo,
            LocalDate transferDate,
            UUID skuId,
            String skuCode,
            String batchNumber,
            UUID fromWarehouseId,
            String fromWarehouseCode,
            UUID toWarehouseId,
            String toWarehouseCode,
            BigDecimal quantity,
            String remarks
    ) {}

    public record StockAdjustmentRequest(
            @NotNull LocalDate adjustmentDate,
            @NotNull UUID batchId,
            @NotNull @Digits(integer = 12, fraction = 3) BigDecimal quantityDelta,
            @NotBlank @Size(max = 300) String reason
    ) {}

    public record StockAdjustmentDto(
            UUID id,
            String adjustmentNo,
            LocalDate adjustmentDate,
            UUID batchId,
            String batchNumber,
            UUID skuId,
            String skuCode,
            UUID warehouseId,
            String warehouseCode,
            BigDecimal quantityDelta,
            String reason,
            ApprovalStatus status,
            String approvedBy,
            Instant approvedAt,
            UUID journalEntryId
    ) {}

    public record ConsumedBatchSlice(
            StockBatch batch,
            BigDecimal quantityConsumed,
            BigDecimal unitCost,
            BigDecimal totalCost
    ) {}

    public record FinishedGoodsStockRow(
            UUID skuId,
            String skuCode,
            String skuName,
            ItemType itemType,
            UUID warehouseId,
            String warehouseCode,
            String warehouseName,
            BigDecimal packWeightKg,
            BigDecimal mrp,
            BigDecimal releasedQtyKg,
            long releasedPacks,
            BigDecimal holdQtyKg,
            long holdPacks,
            BigDecimal stockValue,
            BigDecimal reorderLevelQty,
            boolean belowReorder,
            LocalDate nearestExpiryDate,
            Long daysToNearestExpiry
    ) {}

    public record UpdateBatchQualityRequest(
            @NotBlank @Size(max = 20) String qualityStatus,
            @Size(max = 300) String remarks
    ) {}
}
