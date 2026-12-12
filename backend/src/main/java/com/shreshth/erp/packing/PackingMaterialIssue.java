package com.shreshth.erp.packing;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.StockBatch;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "packing_material_issues")
public class PackingMaterialIssue extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "packing_order_id", nullable = false)
    private PackingOrder packingOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "packaging_sku_id", nullable = false)
    private Sku packagingSku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_batch_id")
    private StockBatch sourceBatch;

    @Column(name = "issued_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal issuedQty;

    @Column(name = "used_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal usedQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "returned_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal returnedQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "damaged_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal damagedQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "total_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCost = ScaleConstants.money(BigDecimal.ZERO);

    public PackingOrder getPackingOrder() { return packingOrder; }
    public void setPackingOrder(PackingOrder packingOrder) { this.packingOrder = packingOrder; }
    public Sku getPackagingSku() { return packagingSku; }
    public void setPackagingSku(Sku packagingSku) { this.packagingSku = packagingSku; }
    public Warehouse getWarehouse() { return warehouse; }
    public void setWarehouse(Warehouse warehouse) { this.warehouse = warehouse; }
    public StockBatch getSourceBatch() { return sourceBatch; }
    public void setSourceBatch(StockBatch sourceBatch) { this.sourceBatch = sourceBatch; }
    public BigDecimal getIssuedQty() { return issuedQty; }
    public void setIssuedQty(BigDecimal issuedQty) { this.issuedQty = ScaleConstants.weight(issuedQty); }
    public BigDecimal getUsedQty() { return usedQty; }
    public void setUsedQty(BigDecimal usedQty) { this.usedQty = ScaleConstants.weight(usedQty); }
    public BigDecimal getReturnedQty() { return returnedQty; }
    public void setReturnedQty(BigDecimal returnedQty) { this.returnedQty = ScaleConstants.weight(returnedQty); }
    public BigDecimal getDamagedQty() { return damagedQty; }
    public void setDamagedQty(BigDecimal damagedQty) { this.damagedQty = ScaleConstants.weight(damagedQty); }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = ScaleConstants.money(unitCost); }
    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = ScaleConstants.money(totalCost); }
}
