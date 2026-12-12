package com.shreshth.erp.boms;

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
import java.util.List;
import java.util.UUID;

public final class BomDtos {

    private BomDtos() {
    }

    public record BomComponentDto(
            UUID id,
            UUID componentSkuId,
            String componentSkuCode,
            String componentSkuName,
            BigDecimal qtyPerBatch,
            boolean isPackaging,
            String notes
    ) {}

    public record BomComponentRequest(
            @NotNull UUID componentSkuId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal qtyPerBatch,
            boolean isPackaging,
            @Size(max = 250) String notes
    ) {}

    public record BomDto(
            UUID id,
            String code,
            String name,
            BomType bomType,
            UUID outputSkuId,
            String outputSkuCode,
            String outputSkuName,
            BigDecimal outputQty,
            BigDecimal expectedYieldPercent,
            int versionNo,
            boolean active,
            List<BomComponentDto> components,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record BomRequest(
            @NotBlank @Size(max = 40) String code,
            @NotBlank @Size(max = 160) String name,
            @NotNull BomType bomType,
            @NotNull UUID outputSkuId,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal outputQty,
            @NotNull @DecimalMin("1.000") @DecimalMax("100.000") @Digits(integer = 3, fraction = 3) BigDecimal expectedYieldPercent,
            @Min(1) int versionNo,
            boolean active,
            @NotEmpty @Valid List<BomComponentRequest> components
    ) {}
}
