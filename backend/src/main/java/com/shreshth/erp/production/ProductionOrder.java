package com.shreshth.erp.production;

import com.shreshth.erp.boms.Bom;
import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "production_orders")
public class ProductionOrder extends BaseTenantEntity {

    @Column(name = "batch_number", nullable = false, length = 50)
    private String batchNumber;

    @Column(name = "production_date", nullable = false)
    private LocalDate productionDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bom_id")
    private Bom bom;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "input_sku_id", nullable = false)
    private Sku inputSku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "output_sku_id", nullable = false)
    private Sku outputSku;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "byproduct_sku_id")
    private Sku byproductSku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_warehouse_id", nullable = false)
    private Warehouse sourceWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "output_warehouse_id", nullable = false)
    private Warehouse outputWarehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "byproduct_warehouse_id")
    private Warehouse byproductWarehouse;

    @Column(name = "machine_line", length = 80)
    private String machineLine;

    @Column(name = "supervisor_name", length = 120)
    private String supervisorName;

    @Column(name = "planned_input_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal plannedInputKg;

    @Column(name = "actual_input_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal actualInputKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "flour_output_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal flourOutputKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "byproduct_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal byproductKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "wastage_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal wastageKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "yield_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal yieldPercent = ScaleConstants.percent(BigDecimal.ZERO);

    @Column(name = "yield_alert", nullable = false)
    private boolean yieldAlert = false;

    @Column(name = "raw_material_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal rawMaterialCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "direct_labour_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal directLabourCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "overhead_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal overheadCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "total_wip_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalWipCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "output_unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal outputUnitCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "quality_status", nullable = false, length = 20)
    private String qualityStatus = "PENDING";

    @Column(name = "status", nullable = false, length = 20)
    private String status = "PLANNED";

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "closed_by", length = 120)
    private String closedBy;

    @Column(name = "issue_journal_id")
    private UUID issueJournalId;

    @Column(name = "close_journal_id")
    private UUID closeJournalId;

    @Column(name = "remarks", length = 300)
    private String remarks;

    @OneToMany(mappedBy = "productionOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductionMaterialIssue> materialIssues = new ArrayList<>();

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }
    public LocalDate getProductionDate() { return productionDate; }
    public void setProductionDate(LocalDate productionDate) { this.productionDate = productionDate; }
    public Bom getBom() { return bom; }
    public void setBom(Bom bom) { this.bom = bom; }
    public Sku getInputSku() { return inputSku; }
    public void setInputSku(Sku inputSku) { this.inputSku = inputSku; }
    public Sku getOutputSku() { return outputSku; }
    public void setOutputSku(Sku outputSku) { this.outputSku = outputSku; }
    public Sku getByproductSku() { return byproductSku; }
    public void setByproductSku(Sku byproductSku) { this.byproductSku = byproductSku; }
    public Warehouse getSourceWarehouse() { return sourceWarehouse; }
    public void setSourceWarehouse(Warehouse sourceWarehouse) { this.sourceWarehouse = sourceWarehouse; }
    public Warehouse getOutputWarehouse() { return outputWarehouse; }
    public void setOutputWarehouse(Warehouse outputWarehouse) { this.outputWarehouse = outputWarehouse; }
    public Warehouse getByproductWarehouse() { return byproductWarehouse; }
    public void setByproductWarehouse(Warehouse byproductWarehouse) { this.byproductWarehouse = byproductWarehouse; }
    public String getMachineLine() { return machineLine; }
    public void setMachineLine(String machineLine) { this.machineLine = machineLine; }
    public String getSupervisorName() { return supervisorName; }
    public void setSupervisorName(String supervisorName) { this.supervisorName = supervisorName; }
    public BigDecimal getPlannedInputKg() { return plannedInputKg; }
    public void setPlannedInputKg(BigDecimal plannedInputKg) { this.plannedInputKg = ScaleConstants.weight(plannedInputKg); }
    public BigDecimal getActualInputKg() { return actualInputKg; }
    public void setActualInputKg(BigDecimal actualInputKg) { this.actualInputKg = ScaleConstants.weight(actualInputKg); }
    public BigDecimal getFlourOutputKg() { return flourOutputKg; }
    public void setFlourOutputKg(BigDecimal flourOutputKg) { this.flourOutputKg = ScaleConstants.weight(flourOutputKg); }
    public BigDecimal getByproductKg() { return byproductKg; }
    public void setByproductKg(BigDecimal byproductKg) { this.byproductKg = ScaleConstants.weight(byproductKg); }
    public BigDecimal getWastageKg() { return wastageKg; }
    public void setWastageKg(BigDecimal wastageKg) { this.wastageKg = ScaleConstants.weight(wastageKg); }
    public BigDecimal getYieldPercent() { return yieldPercent; }
    public void setYieldPercent(BigDecimal yieldPercent) { this.yieldPercent = ScaleConstants.percent(yieldPercent); }
    public boolean isYieldAlert() { return yieldAlert; }
    public void setYieldAlert(boolean yieldAlert) { this.yieldAlert = yieldAlert; }
    public BigDecimal getRawMaterialCost() { return rawMaterialCost; }
    public void setRawMaterialCost(BigDecimal rawMaterialCost) { this.rawMaterialCost = ScaleConstants.money(rawMaterialCost); }
    public BigDecimal getDirectLabourCost() { return directLabourCost; }
    public void setDirectLabourCost(BigDecimal directLabourCost) { this.directLabourCost = ScaleConstants.money(directLabourCost); }
    public BigDecimal getOverheadCost() { return overheadCost; }
    public void setOverheadCost(BigDecimal overheadCost) { this.overheadCost = ScaleConstants.money(overheadCost); }
    public BigDecimal getTotalWipCost() { return totalWipCost; }
    public void setTotalWipCost(BigDecimal totalWipCost) { this.totalWipCost = ScaleConstants.money(totalWipCost); }
    public BigDecimal getOutputUnitCost() { return outputUnitCost; }
    public void setOutputUnitCost(BigDecimal outputUnitCost) { this.outputUnitCost = ScaleConstants.money(outputUnitCost); }
    public String getQualityStatus() { return qualityStatus; }
    public void setQualityStatus(String qualityStatus) { this.qualityStatus = qualityStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }
    public UUID getIssueJournalId() { return issueJournalId; }
    public void setIssueJournalId(UUID issueJournalId) { this.issueJournalId = issueJournalId; }
    public UUID getCloseJournalId() { return closeJournalId; }
    public void setCloseJournalId(UUID closeJournalId) { this.closeJournalId = closeJournalId; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<ProductionMaterialIssue> getMaterialIssues() { return materialIssues; }
    public void setMaterialIssues(List<ProductionMaterialIssue> materialIssues) { this.materialIssues = materialIssues; }
}
