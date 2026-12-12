package com.shreshth.erp.jobwork;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.StockBatch;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "jobwork_material_issues")
public class JobWorkMaterialIssue extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "jobwork_order_id", nullable = false)
    private JobWorkOrder jobWorkOrder;

    @Column(name = "challan_no", nullable = false, length = 40)
    private String challanNo;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_warehouse_id", nullable = false)
    private Warehouse fromWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_batch_id", nullable = false)
    private StockBatch sourceBatch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "virtual_batch_id")
    private StockBatch virtualBatch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private Sku sku;

    @Column(name = "issued_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal issuedQty;

    @Column(name = "unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitCost;

    @Column(name = "line_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineCost;

    public JobWorkOrder getJobWorkOrder() { return jobWorkOrder; }
    public void setJobWorkOrder(JobWorkOrder jobWorkOrder) { this.jobWorkOrder = jobWorkOrder; }
    public String getChallanNo() { return challanNo; }
    public void setChallanNo(String challanNo) { this.challanNo = challanNo; }
    public LocalDate getIssueDate() { return issueDate; }
    public void setIssueDate(LocalDate issueDate) { this.issueDate = issueDate; }
    public Warehouse getFromWarehouse() { return fromWarehouse; }
    public void setFromWarehouse(Warehouse fromWarehouse) { this.fromWarehouse = fromWarehouse; }
    public StockBatch getSourceBatch() { return sourceBatch; }
    public void setSourceBatch(StockBatch sourceBatch) { this.sourceBatch = sourceBatch; }
    public StockBatch getVirtualBatch() { return virtualBatch; }
    public void setVirtualBatch(StockBatch virtualBatch) { this.virtualBatch = virtualBatch; }
    public Sku getSku() { return sku; }
    public void setSku(Sku sku) { this.sku = sku; }
    public BigDecimal getIssuedQty() { return issuedQty; }
    public void setIssuedQty(BigDecimal issuedQty) { this.issuedQty = ScaleConstants.weight(issuedQty); }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = ScaleConstants.money(unitCost); }
    public BigDecimal getLineCost() { return lineCost; }
    public void setLineCost(BigDecimal lineCost) { this.lineCost = ScaleConstants.money(lineCost); }
}
