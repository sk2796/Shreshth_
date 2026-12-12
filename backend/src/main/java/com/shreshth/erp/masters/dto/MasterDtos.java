package com.shreshth.erp.masters.dto;

import com.shreshth.erp.masters.entity.CustomerCategory;
import com.shreshth.erp.masters.entity.ItemType;
import com.shreshth.erp.masters.entity.ProductCategory;
import com.shreshth.erp.masters.entity.VendorType;
import com.shreshth.erp.masters.entity.WarehouseType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class MasterDtos {

    private MasterDtos() {
    }

    // Units
    public record UnitDto(
            UUID id, String code, String name, BigDecimal conversionToKg, boolean active,
            Instant createdAt, Instant updatedAt
    ) {}

    public record UnitRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 80) String name,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal conversionToKg,
            boolean active
    ) {}

    // GST Tax Rates
    public record TaxRateDto(
            UUID id, String code, String name, String hsnCode,
            BigDecimal cgstPercent, BigDecimal sgstPercent, BigDecimal igstPercent,
            boolean active, Instant createdAt, Instant updatedAt
    ) {}

    public record TaxRateRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 12) String hsnCode,
            @NotNull @DecimalMin("0.000") @DecimalMax("50.000") @Digits(integer = 3, fraction = 3) BigDecimal cgstPercent,
            @NotNull @DecimalMin("0.000") @DecimalMax("50.000") @Digits(integer = 3, fraction = 3) BigDecimal sgstPercent,
            @NotNull @DecimalMin("0.000") @DecimalMax("100.000") @Digits(integer = 3, fraction = 3) BigDecimal igstPercent,
            boolean active
    ) {}

    // Warehouses & Storage Locations
    public record WarehouseDto(
            UUID id, String code, String name, WarehouseType warehouseType,
            String address, BigDecimal capacityKg, boolean active,
            Instant createdAt, Instant updatedAt
    ) {}

    public record WarehouseRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 140) String name,
            @NotNull WarehouseType warehouseType,
            @Size(max = 300) String address,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal capacityKg,
            boolean active
    ) {}

    public record StorageLocationDto(
            UUID id, UUID warehouseId, String warehouseCode, String warehouseName,
            String code, String name, String locationType, boolean active,
            Instant createdAt, Instant updatedAt
    ) {}

    public record StorageLocationRequest(
            @NotNull UUID warehouseId,
            @NotBlank @Size(max = 40) String code,
            @NotBlank @Size(max = 140) String name,
            @Size(max = 30) String locationType,
            boolean active
    ) {}

    // Farmers / Vendors / Job Workers
    public record FarmerDto(
            UUID id, String code, String name, VendorType vendorType, String gstin, String stateCode,
            String phone, String village, String district, String state, String address,
            String bankAccountNo, String ifscCode, String upiId,
            int paymentTermsDays, BigDecimal creditLimit, String materialsSupplied,
            BigDecimal openingBalance, boolean active, Instant createdAt, Instant updatedAt
    ) {}

    public record FarmerRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Pattern(regexp = "^[0-9]{10}$", message = "Phone must be exactly 10 digits") String phone,
            @Size(max = 120) String village,
            @Size(max = 120) String district,
            @Size(max = 80) String state,
            @Size(max = 400) String address,
            @Size(max = 34) String bankAccountNo,
            @Size(max = 15) String ifscCode,
            @Size(max = 100) String upiId,
            @NotNull @Digits(integer = 13, fraction = 2) BigDecimal openingBalance,
            boolean active,
            VendorType vendorType,
            @Pattern(regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$", message = "Invalid GSTIN format")
            String gstin,
            @Pattern(regexp = "^$|^[0-9]{2}$", message = "State code must be 2 digits")
            String stateCode,
            @Min(0) Integer paymentTermsDays,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal creditLimit,
            @Size(max = 300) String materialsSupplied
    ) {
        public FarmerRequest(
                String code, String name, String phone, String village, String district,
                String state, String address, String bankAccountNo, String ifscCode,
                String upiId, BigDecimal openingBalance, boolean active
        ) {
            this(code, name, phone, village, district, state, address, bankAccountNo, ifscCode, upiId,
                    openingBalance, active, VendorType.FARMER, null, null, 0, BigDecimal.ZERO, null);
        }
    }

    // Customers
    public record CustomerDto(
            UUID id, String code, String name, String tradeName, CustomerCategory customerCategory, String territory,
            String gstin, String stateCode, String phone, String email, String billingAddress, String shippingAddress,
            BigDecimal creditLimit, int paymentTermsDays, BigDecimal openingBalance,
            boolean active, Instant createdAt, Instant updatedAt
    ) {}

    public record CustomerRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 180) String name,
            @Size(max = 180) String tradeName,
            @Pattern(regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$", message = "Invalid GSTIN format")
            String gstin,
            @Pattern(regexp = "^$|^[0-9]{2}$", message = "State code must be 2 digits")
            String stateCode,
            @Pattern(regexp = "^$|^[0-9]{10}$", message = "Phone must be exactly 10 digits") String phone,
            @Email @Size(max = 160) String email,
            @Size(max = 400) String billingAddress,
            @Size(max = 400) String shippingAddress,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal creditLimit,
            @Min(0) int paymentTermsDays,
            @NotNull @Digits(integer = 13, fraction = 2) BigDecimal openingBalance,
            boolean active,
            CustomerCategory customerCategory,
            @Size(max = 100) String territory
    ) {
        public CustomerRequest(
                String code, String name, String tradeName, String gstin, String stateCode,
                String phone, String email, String billingAddress, String shippingAddress,
                BigDecimal creditLimit, int paymentTermsDays, BigDecimal openingBalance, boolean active
        ) {
            this(code, name, tradeName, gstin, stateCode, phone, email, billingAddress, shippingAddress,
                    creditLimit, paymentTermsDays, openingBalance, active, CustomerCategory.WHOLESALE, null);
        }
    }

    // Products
    public record ProductDto(
            UUID id, String code, String name, ProductCategory category, ItemType itemType, String hsnCode,
            UUID taxRateId, String taxRateCode, UUID baseUnitId, String baseUnitCode,
            Integer shelfLifeDays, String fssaiLicenseNo, String description, boolean active,
            Instant createdAt, Instant updatedAt
    ) {}

    public record ProductRequest(
            @NotBlank @Size(max = 40) String code,
            @NotBlank @Size(max = 180) String name,
            @NotNull ProductCategory category,
            @NotBlank @Size(max = 12) String hsnCode,
            @NotNull UUID taxRateId,
            @NotNull UUID baseUnitId,
            @Size(max = 400) String description,
            boolean active,
            ItemType itemType,
            @Min(1) Integer shelfLifeDays,
            @Size(max = 30) String fssaiLicenseNo
    ) {}

    // SKUs
    public record SkuDto(
            UUID id, UUID productId, String productCode, String productName, ItemType itemType,
            UUID unitId, String unitCode, String code, String name,
            BigDecimal packWeightKg, BigDecimal mrp, BigDecimal defaultSellingPrice,
            BigDecimal reorderLevelQty, String barcode, Integer shelfLifeDays, String fssaiLicenseNo,
            boolean active, boolean sellable, Instant createdAt, Instant updatedAt
    ) {}

    public record SkuRequest(
            @NotNull UUID productId,
            @NotNull UUID unitId,
            @NotBlank @Size(max = 50) String code,
            @NotBlank @Size(max = 180) String name,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal packWeightKg,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal mrp,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal defaultSellingPrice,
            @NotNull @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal reorderLevelQty,
            @Size(max = 64) String barcode,
            boolean active,
            @Min(1) Integer shelfLifeDays,
            @Size(max = 30) String fssaiLicenseNo,
            Boolean sellable
    ) {
        public SkuRequest(
                UUID productId, UUID unitId, String code, String name,
                BigDecimal packWeightKg, BigDecimal mrp, BigDecimal defaultSellingPrice,
                BigDecimal reorderLevelQty, String barcode, boolean active,
                Integer shelfLifeDays, String fssaiLicenseNo
        ) {
            this(productId, unitId, code, name, packWeightKg, mrp, defaultSellingPrice,
                    reorderLevelQty, barcode, active, shelfLifeDays, fssaiLicenseNo, null);
        }
    }

    // Price Lists
    public record PriceListItemDto(
            UUID id, UUID skuId, String skuCode, String skuName,
            BigDecimal unitPrice, BigDecimal minOrderQty
    ) {}

    public record PriceListItemRequest(
            @NotNull UUID skuId,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal unitPrice,
            @NotNull @DecimalMin("0.001") @Digits(integer = 12, fraction = 3) BigDecimal minOrderQty
    ) {}

    public record PriceListDto(
            UUID id, String code, String name, LocalDate effectiveFrom, LocalDate effectiveTo,
            boolean isDefault, boolean active, List<PriceListItemDto> items,
            Instant createdAt, Instant updatedAt
    ) {}

    public record PriceListRequest(
            @NotBlank @Size(max = 40) String code,
            @NotBlank @Size(max = 160) String name,
            @NotNull LocalDate effectiveFrom,
            LocalDate effectiveTo,
            boolean isDefault,
            boolean active,
            @Valid List<PriceListItemRequest> items
    ) {}
}
