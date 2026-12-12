package com.shreshth.erp.production;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "production_adjustments")
public class ProductionAdjustment extends BaseTenantEntity {

    @Column(name = "adjustment_no", nullable = false, length = 40)
    private String adjustmentNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_order_id", nullable = false)
    private ProductionOrder productionOrder;

    @Column(name = "adjustment_date", nullable = false)
    private LocalDate adjustmentDate;

    @Column(name = "flour_delta_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal flourDeltaKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "byproduct_delta_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal byproductDeltaKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "reason", nullable = false, length = 300)
    private String reason;

    @Column(name = "approved_by", length = 120)
    private String approvedBy;

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    public String getAdjustmentNo() { return adjustmentNo; }
    public void setAdjustmentNo(String adjustmentNo) { this.adjustmentNo = adjustmentNo; }
    public ProductionOrder getProductionOrder() { return productionOrder; }
    public void setProductionOrder(ProductionOrder productionOrder) { this.productionOrder = productionOrder; }
    public LocalDate getAdjustmentDate() { return adjustmentDate; }
    public void setAdjustmentDate(LocalDate adjustmentDate) { this.adjustmentDate = adjustmentDate; }
    public BigDecimal getFlourDeltaKg() { return flourDeltaKg; }
    public void setFlourDeltaKg(BigDecimal flourDeltaKg) { this.flourDeltaKg = ScaleConstants.weight(flourDeltaKg); }
    public BigDecimal getByproductDeltaKg() { return byproductDeltaKg; }
    public void setByproductDeltaKg(BigDecimal byproductDeltaKg) { this.byproductDeltaKg = ScaleConstants.weight(byproductDeltaKg); }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
}
