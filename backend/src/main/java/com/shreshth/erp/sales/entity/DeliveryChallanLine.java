package com.shreshth.erp.sales.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.StockBatch;
import com.shreshth.erp.masters.entity.Sku;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "delivery_challan_lines")
public class DeliveryChallanLine extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "challan_id", nullable = false)
    private DeliveryChallan challan;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sales_order_line_id")
    private SalesOrderLine salesOrderLine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private Sku sku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private StockBatch batch;

    @Column(name = "dispatched_packs", nullable = false)
    private int dispatchedPacks;

    @Column(name = "dispatched_qty_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal dispatchedQtyKg;

    @Column(name = "unit_cost_per_kg", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitCostPerKg = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "cogs_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal cogsAmount = ScaleConstants.money(BigDecimal.ZERO);

    public DeliveryChallan getChallan() { return challan; }
    public void setChallan(DeliveryChallan challan) { this.challan = challan; }
    public SalesOrderLine getSalesOrderLine() { return salesOrderLine; }
    public void setSalesOrderLine(SalesOrderLine salesOrderLine) { this.salesOrderLine = salesOrderLine; }
    public Sku getSku() { return sku; }
    public void setSku(Sku sku) { this.sku = sku; }
    public StockBatch getBatch() { return batch; }
    public void setBatch(StockBatch batch) { this.batch = batch; }
    public int getDispatchedPacks() { return dispatchedPacks; }
    public void setDispatchedPacks(int dispatchedPacks) { this.dispatchedPacks = dispatchedPacks; }
    public BigDecimal getDispatchedQtyKg() { return dispatchedQtyKg; }
    public void setDispatchedQtyKg(BigDecimal dispatchedQtyKg) { this.dispatchedQtyKg = ScaleConstants.weight(dispatchedQtyKg); }
    public BigDecimal getUnitCostPerKg() { return unitCostPerKg; }
    public void setUnitCostPerKg(BigDecimal unitCostPerKg) { this.unitCostPerKg = ScaleConstants.money(unitCostPerKg); }
    public BigDecimal getCogsAmount() { return cogsAmount; }
    public void setCogsAmount(BigDecimal cogsAmount) { this.cogsAmount = ScaleConstants.money(cogsAmount); }
}
