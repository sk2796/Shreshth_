package com.shreshth.erp.inventory;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.StorageLocation;
import com.shreshth.erp.masters.entity.Warehouse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "stock_transactions")
public class StockTransaction extends BaseTenantEntity {

    @Column(name = "tx_no", nullable = false, length = 40)
    private String txNo;

    @Column(name = "tx_date", nullable = false)
    private LocalDate txDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "tx_type", nullable = false, length = 30)
    private StockTxType txType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private Sku sku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private StockBatch batch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "storage_location_id")
    private StorageLocation storageLocation;

    @Column(name = "inward_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal inwardQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "outward_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal outwardQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "balance_after", nullable = false, precision = 15, scale = 3)
    private BigDecimal balanceAfter;

    @Column(name = "unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "total_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalValue = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "reference_type", length = 40)
    private String referenceType;

    @Column(name = "reference_id")
    private UUID referenceId;

    @Column(name = "remarks", length = 300)
    private String remarks;

    public String getTxNo() { return txNo; }
    public void setTxNo(String txNo) { this.txNo = txNo; }
    public LocalDate getTxDate() { return txDate; }
    public void setTxDate(LocalDate txDate) { this.txDate = txDate; }
    public StockTxType getTxType() { return txType; }
    public void setTxType(StockTxType txType) { this.txType = txType; }
    public Sku getSku() { return sku; }
    public void setSku(Sku sku) { this.sku = sku; }
    public StockBatch getBatch() { return batch; }
    public void setBatch(StockBatch batch) { this.batch = batch; }
    public Warehouse getWarehouse() { return warehouse; }
    public void setWarehouse(Warehouse warehouse) { this.warehouse = warehouse; }
    public StorageLocation getStorageLocation() { return storageLocation; }
    public void setStorageLocation(StorageLocation storageLocation) { this.storageLocation = storageLocation; }
    public BigDecimal getInwardQty() { return inwardQty; }
    public void setInwardQty(BigDecimal inwardQty) { this.inwardQty = ScaleConstants.weight(inwardQty); }
    public BigDecimal getOutwardQty() { return outwardQty; }
    public void setOutwardQty(BigDecimal outwardQty) { this.outwardQty = ScaleConstants.weight(outwardQty); }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(BigDecimal balanceAfter) { this.balanceAfter = ScaleConstants.weight(balanceAfter); }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = ScaleConstants.money(unitCost); }
    public BigDecimal getTotalValue() { return totalValue; }
    public void setTotalValue(BigDecimal totalValue) { this.totalValue = ScaleConstants.money(totalValue); }
    public String getReferenceType() { return referenceType; }
    public void setReferenceType(String referenceType) { this.referenceType = referenceType; }
    public UUID getReferenceId() { return referenceId; }
    public void setReferenceId(UUID referenceId) { this.referenceId = referenceId; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
