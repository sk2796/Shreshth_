package com.shreshth.erp.procurement.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Sku;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "goods_receipt_lines")
public class GoodsReceiptLine extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "grn_id", nullable = false)
    private GoodsReceipt goodsReceipt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "po_line_id")
    private PurchaseOrderLine poLine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private Sku sku;

    @Column(name = "bag_count")
    private Integer bagCount;

    @Column(name = "gross_weight_kg", precision = 15, scale = 3)
    private BigDecimal grossWeightKg;

    @Column(name = "tare_weight_kg", precision = 15, scale = 3)
    private BigDecimal tareWeightKg;

    @Column(name = "received_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal receivedQty;

    @Column(name = "accepted_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal acceptedQty;

    @Column(name = "rejected_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal rejectedQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "invoiced_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal invoicedQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "unit_rate", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitRate;

    @Column(name = "moisture_percent", precision = 6, scale = 3)
    private BigDecimal moisturePercent;

    @Column(name = "foreign_matter_percent", precision = 6, scale = 3)
    private BigDecimal foreignMatterPercent;

    @Column(name = "batch_number", nullable = false, length = 60)
    private String batchNumber;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "qc_line_status", nullable = false, length = 20)
    private String qcLineStatus = "PASSED";

    public GoodsReceipt getGoodsReceipt() { return goodsReceipt; }
    public void setGoodsReceipt(GoodsReceipt goodsReceipt) { this.goodsReceipt = goodsReceipt; }
    public PurchaseOrderLine getPoLine() { return poLine; }
    public void setPoLine(PurchaseOrderLine poLine) { this.poLine = poLine; }
    public Sku getSku() { return sku; }
    public void setSku(Sku sku) { this.sku = sku; }
    public Integer getBagCount() { return bagCount; }
    public void setBagCount(Integer bagCount) { this.bagCount = bagCount; }
    public BigDecimal getGrossWeightKg() { return grossWeightKg; }
    public void setGrossWeightKg(BigDecimal grossWeightKg) { this.grossWeightKg = ScaleConstants.weight(grossWeightKg); }
    public BigDecimal getTareWeightKg() { return tareWeightKg; }
    public void setTareWeightKg(BigDecimal tareWeightKg) { this.tareWeightKg = ScaleConstants.weight(tareWeightKg); }
    public BigDecimal getReceivedQty() { return receivedQty; }
    public void setReceivedQty(BigDecimal receivedQty) { this.receivedQty = ScaleConstants.weight(receivedQty); }
    public BigDecimal getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(BigDecimal acceptedQty) { this.acceptedQty = ScaleConstants.weight(acceptedQty); }
    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal rejectedQty) { this.rejectedQty = ScaleConstants.weight(rejectedQty); }
    public BigDecimal getInvoicedQty() { return invoicedQty; }
    public void setInvoicedQty(BigDecimal invoicedQty) { this.invoicedQty = ScaleConstants.weight(invoicedQty); }
    public BigDecimal getUnitRate() { return unitRate; }
    public void setUnitRate(BigDecimal unitRate) { this.unitRate = ScaleConstants.money(unitRate); }
    public BigDecimal getMoisturePercent() { return moisturePercent; }
    public void setMoisturePercent(BigDecimal moisturePercent) { this.moisturePercent = ScaleConstants.percent(moisturePercent); }
    public BigDecimal getForeignMatterPercent() { return foreignMatterPercent; }
    public void setForeignMatterPercent(BigDecimal foreignMatterPercent) { this.foreignMatterPercent = ScaleConstants.percent(foreignMatterPercent); }
    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public String getQcLineStatus() { return qcLineStatus; }
    public void setQcLineStatus(String qcLineStatus) { this.qcLineStatus = qcLineStatus; }
}
