package com.shreshth.erp.production;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ProductionDtos {

    private ProductionDtos() {
    }

    public record CreateProductionOrderRequest(
            @Size(max = 50) String batchNumber,
            @NotNull LocalDate productionDate,
            UUID bomId,
            @NotNull UUID inputSkuId,
            @NotNull UUID outputSkuId,
            UUID byproductSkuId,
            @NotNull UUID sourceWarehouseId,
            @NotNull UUID outputWarehouseId,
            UUID byproductWarehouseId,
            @Size(max = 80) String machineLine,
            @Size(max = 120) String supervisorName,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal plannedInputKg,
            @Size(max = 300) String remarks
    ) {}

    public record IssueMaterialRequest(
            @NotNull LocalDate issueDate,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal inputQtyKg,
            @Size(max = 250) String remarks
    ) {}

    public record CloseBatchRequest(
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal flourOutputKg,
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal byproductKg,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal directLabourCost,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal overheadCost,
            LocalDate expiryDate,
            @Size(max = 300) String remarks
    ) {}

    public record QualityCheckRequest(
            @DecimalMin("0.000") @DecimalMax("100.000") @Digits(integer = 3, fraction = 3) BigDecimal moisturePercent,
            @Size(max = 250) String granulationNotes,
            boolean sensoryOk,
            @NotBlank String result,
            @Size(max = 300) String remarks
    ) {}

    public record ProductionAdjustmentRequest(
            @NotNull LocalDate adjustmentDate,
            @NotNull @Digits(integer = 12, fraction = 3) BigDecimal flourDeltaKg,
            @NotNull @Digits(integer = 12, fraction = 3) BigDecimal byproductDeltaKg,
            @NotBlank @Size(max = 300) String reason
    ) {}

    public record MaterialIssueDto(
            UUID id, UUID skuId, String skuCode, UUID batchId, String batchNumber,
            BigDecimal issuedQty, BigDecimal unitCost, BigDecimal lineCost
    ) {}

    public record AdjustmentDto(
            UUID id, String adjustmentNo, LocalDate adjustmentDate,
            BigDecimal flourDeltaKg, BigDecimal byproductDeltaKg,
            String reason, String approvedBy
    ) {}

    public record QualityCheckDto(
            UUID id, Instant checkedAt, String checkedBy, BigDecimal moisturePercent,
            String granulationNotes, boolean sensoryOk, String result, String remarks
    ) {}

    public record ProductionOrderDto(
            UUID id, String batchNumber, LocalDate productionDate,
            UUID bomId, String bomCode,
            UUID inputSkuId, String inputSkuCode, String inputSkuName,
            UUID outputSkuId, String outputSkuCode, String outputSkuName,
            UUID byproductSkuId, String byproductSkuCode,
            UUID sourceWarehouseId, String sourceWarehouseCode,
            UUID outputWarehouseId, String outputWarehouseCode,
            UUID byproductWarehouseId, String machineLine, String supervisorName,
            BigDecimal plannedInputKg, BigDecimal actualInputKg,
            BigDecimal flourOutputKg, BigDecimal byproductKg,
            BigDecimal wastageKg, BigDecimal yieldPercent, boolean yieldAlert,
            BigDecimal effectiveFlourKg, BigDecimal effectiveByproductKg,
            BigDecimal effectiveWastageKg, BigDecimal effectiveYieldPercent,
            BigDecimal rawMaterialCost, BigDecimal directLabourCost,
            BigDecimal overheadCost, BigDecimal totalWipCost, BigDecimal outputUnitCost,
            String qualityStatus, String status, Instant closedAt, String closedBy,
            String remarks,
            List<MaterialIssueDto> materialIssues,
            List<AdjustmentDto> adjustments,
            List<QualityCheckDto> qualityChecks
    ) {}
}
