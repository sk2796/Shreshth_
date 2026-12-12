package com.shreshth.erp.packing;

import com.shreshth.erp.boms.Bom;
import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.StockBatch;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.production.ProductionOrder;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "packing_orders")
public class PackingOrder extends BaseTenantEntity {

    @Column(name = "packing_no", nullable = false, length = 40)
    private String packingNo;

    @Column(name = "packing_date", nullable = false)
    private LocalDate packingDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "production_order_id")
    private ProductionOrder productionOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_batch_id")
    private StockBatch sourceBatch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bom_id")
    private Bom bom;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bulk_sku_id", nullable = false)
    private Sku bulkSku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bulk_warehouse_id", nullable = false)
    private Warehouse bulkWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_sku_id", nullable = false)
    private Sku targetSku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_warehouse_id", nullable = false)
    private Warehouse targetWarehouse;

    @Column(name = "line_name", length = 80)
    private String lineName;

    @Column(name = "pack_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal packWeightKg;

    @Column(name = "planned_bulk_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal plannedBulkKg;

    @Column(name = "bulk_issued_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal bulkIssuedKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "expected_pack_count", nullable = false)
    private int expectedPackCount = 0;

    @Column(name = "actual_pack_count", nullable = false)
    private int actualPackCount = 0;

    @Column(name = "packed_equivalent_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal packedEquivalentKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "remaining_bulk_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal remainingBulkKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "packing_loss_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal packingLossKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "loss_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal lossPercent = ScaleConstants.percent(BigDecimal.ZERO);

    @Column(name = "loss_alert", nullable = false)
    private boolean lossAlert = false;

    @Column(name = "bulk_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal bulkCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "packaging_material_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal packagingMaterialCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "labour_overhead_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal labourOverheadCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "total_packed_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalPackedCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "cost_per_pack", nullable = false, precision = 15, scale = 2)
    private BigDecimal costPerPack = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "mfg_date")
    private LocalDate mfgDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "mrp", nullable = false, precision = 15, scale = 2)
    private BigDecimal mrp = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "quality_status", nullable = false, length = 20)
    private String qualityStatus = "PENDING";

    @Column(name = "status", nullable = false, length = 25)
    private String status = "OPEN";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "output_batch_id")
    private StockBatch outputBatch;

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    @Column(name = "variance_reason", length = 300)
    private String varianceReason;

    @Column(name = "remarks", length = 300)
    private String remarks;

    @OneToMany(mappedBy = "packingOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PackingMaterialIssue> materialIssues = new ArrayList<>();

    public String getPackingNo() { return packingNo; }
    public void setPackingNo(String packingNo) { this.packingNo = packingNo; }
    public LocalDate getPackingDate() { return packingDate; }
    public void setPackingDate(LocalDate packingDate) { this.packingDate = packingDate; }
    public ProductionOrder getProductionOrder() { return productionOrder; }
    public void setProductionOrder(ProductionOrder productionOrder) { this.productionOrder = productionOrder; }
    public StockBatch getSourceBatch() { return sourceBatch; }
    public void setSourceBatch(StockBatch sourceBatch) { this.sourceBatch = sourceBatch; }
    public Bom getBom() { return bom; }
    public void setBom(Bom bom) { this.bom = bom; }
    public Sku getBulkSku() { return bulkSku; }
    public void setBulkSku(Sku bulkSku) { this.bulkSku = bulkSku; }
    public Warehouse getBulkWarehouse() { return bulkWarehouse; }
    public void setBulkWarehouse(Warehouse bulkWarehouse) { this.bulkWarehouse = bulkWarehouse; }
    public Sku getTargetSku() { return targetSku; }
    public void setTargetSku(Sku targetSku) { this.targetSku = targetSku; }
    public Warehouse getTargetWarehouse() { return targetWarehouse; }
    public void setTargetWarehouse(Warehouse targetWarehouse) { this.targetWarehouse = targetWarehouse; }
    public String getLineName() { return lineName; }
    public void setLineName(String lineName) { this.lineName = lineName; }
    public BigDecimal getPackWeightKg() { return packWeightKg; }
    public void setPackWeightKg(BigDecimal packWeightKg) { this.packWeightKg = ScaleConstants.weight(packWeightKg); }
    public BigDecimal getPlannedBulkKg() { return plannedBulkKg; }
    public void setPlannedBulkKg(BigDecimal plannedBulkKg) { this.plannedBulkKg = ScaleConstants.weight(plannedBulkKg); }
    public BigDecimal getBulkIssuedKg() { return bulkIssuedKg; }
    public void setBulkIssuedKg(BigDecimal bulkIssuedKg) { this.bulkIssuedKg = ScaleConstants.weight(bulkIssuedKg); }
    public int getExpectedPackCount() { return expectedPackCount; }
    public void setExpectedPackCount(int expectedPackCount) { this.expectedPackCount = expectedPackCount; }
    public int getActualPackCount() { return actualPackCount; }
    public void setActualPackCount(int actualPackCount) { this.actualPackCount = actualPackCount; }
    public BigDecimal getPackedEquivalentKg() { return packedEquivalentKg; }
    public void setPackedEquivalentKg(BigDecimal packedEquivalentKg) { this.packedEquivalentKg = ScaleConstants.weight(packedEquivalentKg); }
    public BigDecimal getRemainingBulkKg() { return remainingBulkKg; }
    public void setRemainingBulkKg(BigDecimal remainingBulkKg) { this.remainingBulkKg = ScaleConstants.weight(remainingBulkKg); }
    public BigDecimal getPackingLossKg() { return packingLossKg; }
    public void setPackingLossKg(BigDecimal packingLossKg) { this.packingLossKg = ScaleConstants.weight(packingLossKg); }
    public BigDecimal getLossPercent() { return lossPercent; }
    public void setLossPercent(BigDecimal lossPercent) { this.lossPercent = ScaleConstants.percent(lossPercent); }
    public boolean isLossAlert() { return lossAlert; }
    public void setLossAlert(boolean lossAlert) { this.lossAlert = lossAlert; }
    public BigDecimal getBulkCost() { return bulkCost; }
    public void setBulkCost(BigDecimal bulkCost) { this.bulkCost = ScaleConstants.money(bulkCost); }
    public BigDecimal getPackagingMaterialCost() { return packagingMaterialCost; }
    public void setPackagingMaterialCost(BigDecimal packagingMaterialCost) { this.packagingMaterialCost = ScaleConstants.money(packagingMaterialCost); }
    public BigDecimal getLabourOverheadCost() { return labourOverheadCost; }
    public void setLabourOverheadCost(BigDecimal labourOverheadCost) { this.labourOverheadCost = ScaleConstants.money(labourOverheadCost); }
    public BigDecimal getTotalPackedCost() { return totalPackedCost; }
    public void setTotalPackedCost(BigDecimal totalPackedCost) { this.totalPackedCost = ScaleConstants.money(totalPackedCost); }
    public BigDecimal getCostPerPack() { return costPerPack; }
    public void setCostPerPack(BigDecimal costPerPack) { this.costPerPack = ScaleConstants.money(costPerPack); }
    public LocalDate getMfgDate() { return mfgDate; }
    public void setMfgDate(LocalDate mfgDate) { this.mfgDate = mfgDate; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public BigDecimal getMrp() { return mrp; }
    public void setMrp(BigDecimal mrp) { this.mrp = ScaleConstants.money(mrp); }
    public String getQualityStatus() { return qualityStatus; }
    public void setQualityStatus(String qualityStatus) { this.qualityStatus = qualityStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public StockBatch getOutputBatch() { return outputBatch; }
    public void setOutputBatch(StockBatch outputBatch) { this.outputBatch = outputBatch; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getVarianceReason() { return varianceReason; }
    public void setVarianceReason(String varianceReason) { this.varianceReason = varianceReason; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<PackingMaterialIssue> getMaterialIssues() { return materialIssues; }
    public void setMaterialIssues(List<PackingMaterialIssue> materialIssues) { this.materialIssues = materialIssues; }
}
