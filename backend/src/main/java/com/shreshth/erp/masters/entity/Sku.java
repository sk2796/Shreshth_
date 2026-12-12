package com.shreshth.erp.masters.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "skus")
public class Sku extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unit_id", nullable = false)
    private Unit unit;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 180)
    private String name;

    @Column(name = "pack_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal packWeightKg;

    @Column(name = "mrp", nullable = false, precision = 15, scale = 2)
    private BigDecimal mrp = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "default_selling_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal defaultSellingPrice = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "reorder_level_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal reorderLevelQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "barcode", length = 64)
    private String barcode;

    @Column(name = "shelf_life_days")
    private Integer shelfLifeDays;

    @Column(name = "fssai_license_no", length = 30)
    private String fssaiLicenseNo;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "sellable", nullable = false)
    private boolean sellable = true;

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public Unit getUnit() {
        return unit;
    }

    public void setUnit(Unit unit) {
        this.unit = unit;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getPackWeightKg() {
        return packWeightKg;
    }

    public void setPackWeightKg(BigDecimal packWeightKg) {
        this.packWeightKg = ScaleConstants.weight(packWeightKg);
    }

    public BigDecimal getMrp() {
        return mrp;
    }

    public void setMrp(BigDecimal mrp) {
        this.mrp = ScaleConstants.money(mrp);
    }

    public BigDecimal getDefaultSellingPrice() {
        return defaultSellingPrice;
    }

    public void setDefaultSellingPrice(BigDecimal defaultSellingPrice) {
        this.defaultSellingPrice = ScaleConstants.money(defaultSellingPrice);
    }

    public BigDecimal getReorderLevelQty() {
        return reorderLevelQty;
    }

    public void setReorderLevelQty(BigDecimal reorderLevelQty) {
        this.reorderLevelQty = ScaleConstants.weight(reorderLevelQty);
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public Integer getShelfLifeDays() {
        return shelfLifeDays;
    }

    public void setShelfLifeDays(Integer shelfLifeDays) {
        this.shelfLifeDays = shelfLifeDays;
    }

    public String getFssaiLicenseNo() {
        return fssaiLicenseNo;
    }

    public void setFssaiLicenseNo(String fssaiLicenseNo) {
        this.fssaiLicenseNo = fssaiLicenseNo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isSellable() {
        return sellable;
    }

    public void setSellable(boolean sellable) {
        this.sellable = sellable;
    }
}
