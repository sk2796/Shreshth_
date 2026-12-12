package com.shreshth.erp.packagingjobwork;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.StockBatch;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "packaging_jobwork_receipts")
public class PackagingJobWorkReceipt extends BaseTenantEntity {

    @Column(name = "receipt_no", nullable = false, length = 40)
    private String receiptNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pkg_jobwork_id", nullable = false)
    private PackagingJobWorkOrder pkgJobWorkOrder;

    @Column(name = "receipt_date", nullable = false)
    private LocalDate receiptDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fg_warehouse_id", nullable = false)
    private Warehouse fgWarehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bulk_return_wh_id")
    private Warehouse bulkReturnWh;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pkg_return_wh_id")
    private Warehouse pkgReturnWh;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "packaging_sku_id")
    private Sku packagingSku;

    @Column(name = "packs_received", nullable = false)
    private int packsReceived = 0;

    @Column(name = "equivalent_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal equivalentKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "returned_bulk_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal returnedBulkKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "returned_pkg_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal returnedPkgQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "damaged_pkg_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal damagedPkgQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "process_loss_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal processLossKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "job_work_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal jobWorkCharges = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "cost_per_pack", nullable = false, precision = 15, scale = 2)
    private BigDecimal costPerPack = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "mfg_date")
    private LocalDate mfgDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "quality_status", nullable = false, length = 20)
    private String qualityStatus = "PASSED";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "output_batch_id")
    private StockBatch outputBatch;

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    @Column(name = "remarks", length = 300)
    private String remarks;

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public PackagingJobWorkOrder getPkgJobWorkOrder() { return pkgJobWorkOrder; }
    public void setPkgJobWorkOrder(PackagingJobWorkOrder pkgJobWorkOrder) { this.pkgJobWorkOrder = pkgJobWorkOrder; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }
    public Warehouse getFgWarehouse() { return fgWarehouse; }
    public void setFgWarehouse(Warehouse fgWarehouse) { this.fgWarehouse = fgWarehouse; }
    public Warehouse getBulkReturnWh() { return bulkReturnWh; }
    public void setBulkReturnWh(Warehouse bulkReturnWh) { this.bulkReturnWh = bulkReturnWh; }
    public Warehouse getPkgReturnWh() { return pkgReturnWh; }
    public void setPkgReturnWh(Warehouse pkgReturnWh) { this.pkgReturnWh = pkgReturnWh; }
    public Sku getPackagingSku() { return packagingSku; }
    public void setPackagingSku(Sku packagingSku) { this.packagingSku = packagingSku; }
    public int getPacksReceived() { return packsReceived; }
    public void setPacksReceived(int packsReceived) { this.packsReceived = packsReceived; }
    public BigDecimal getEquivalentKg() { return equivalentKg; }
    public void setEquivalentKg(BigDecimal equivalentKg) { this.equivalentKg = ScaleConstants.weight(equivalentKg); }
    public BigDecimal getReturnedBulkKg() { return returnedBulkKg; }
    public void setReturnedBulkKg(BigDecimal returnedBulkKg) { this.returnedBulkKg = ScaleConstants.weight(returnedBulkKg); }
    public BigDecimal getReturnedPkgQty() { return returnedPkgQty; }
    public void setReturnedPkgQty(BigDecimal returnedPkgQty) { this.returnedPkgQty = ScaleConstants.weight(returnedPkgQty); }
    public BigDecimal getDamagedPkgQty() { return damagedPkgQty; }
    public void setDamagedPkgQty(BigDecimal damagedPkgQty) { this.damagedPkgQty = ScaleConstants.weight(damagedPkgQty); }
    public BigDecimal getProcessLossKg() { return processLossKg; }
    public void setProcessLossKg(BigDecimal processLossKg) { this.processLossKg = ScaleConstants.weight(processLossKg); }
    public BigDecimal getJobWorkCharges() { return jobWorkCharges; }
    public void setJobWorkCharges(BigDecimal jobWorkCharges) { this.jobWorkCharges = ScaleConstants.money(jobWorkCharges); }
    public BigDecimal getCostPerPack() { return costPerPack; }
    public void setCostPerPack(BigDecimal costPerPack) { this.costPerPack = ScaleConstants.money(costPerPack); }
    public LocalDate getMfgDate() { return mfgDate; }
    public void setMfgDate(LocalDate mfgDate) { this.mfgDate = mfgDate; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public String getQualityStatus() { return qualityStatus; }
    public void setQualityStatus(String qualityStatus) { this.qualityStatus = qualityStatus; }
    public StockBatch getOutputBatch() { return outputBatch; }
    public void setOutputBatch(StockBatch outputBatch) { this.outputBatch = outputBatch; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
