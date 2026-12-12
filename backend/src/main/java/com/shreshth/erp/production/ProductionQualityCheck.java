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
import java.time.Instant;

@Entity
@Table(name = "production_quality_checks")
public class ProductionQualityCheck extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_order_id", nullable = false)
    private ProductionOrder productionOrder;

    @Column(name = "checked_at", nullable = false)
    private Instant checkedAt;

    @Column(name = "checked_by", nullable = false, length = 120)
    private String checkedBy;

    @Column(name = "moisture_percent", precision = 6, scale = 3)
    private BigDecimal moisturePercent;

    @Column(name = "granulation_notes", length = 250)
    private String granulationNotes;

    @Column(name = "sensory_ok", nullable = false)
    private boolean sensoryOk = true;

    @Column(name = "result", nullable = false, length = 20)
    private String result;

    @Column(name = "remarks", length = 300)
    private String remarks;

    public ProductionOrder getProductionOrder() { return productionOrder; }
    public void setProductionOrder(ProductionOrder productionOrder) { this.productionOrder = productionOrder; }
    public Instant getCheckedAt() { return checkedAt; }
    public void setCheckedAt(Instant checkedAt) { this.checkedAt = checkedAt; }
    public String getCheckedBy() { return checkedBy; }
    public void setCheckedBy(String checkedBy) { this.checkedBy = checkedBy; }
    public BigDecimal getMoisturePercent() { return moisturePercent; }
    public void setMoisturePercent(BigDecimal moisturePercent) { this.moisturePercent = ScaleConstants.percent(moisturePercent); }
    public String getGranulationNotes() { return granulationNotes; }
    public void setGranulationNotes(String granulationNotes) { this.granulationNotes = granulationNotes; }
    public boolean isSensoryOk() { return sensoryOk; }
    public void setSensoryOk(boolean sensoryOk) { this.sensoryOk = sensoryOk; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
