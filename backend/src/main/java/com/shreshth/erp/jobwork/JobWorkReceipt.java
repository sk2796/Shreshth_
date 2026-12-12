package com.shreshth.erp.jobwork;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Warehouse;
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
@Table(name = "jobwork_receipts")
public class JobWorkReceipt extends BaseTenantEntity {

    @Column(name = "receipt_no", nullable = false, length = 40)
    private String receiptNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "jobwork_order_id", nullable = false)
    private JobWorkOrder jobWorkOrder;

    @Column(name = "receipt_date", nullable = false)
    private LocalDate receiptDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_warehouse_id", nullable = false)
    private Warehouse toWarehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "byproduct_warehouse_id")
    private Warehouse byproductWarehouse;

    @Column(name = "output_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal outputQty;

    @Column(name = "returned_scrap_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal returnedScrapQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "rejected_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal rejectedQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "process_loss_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal processLossQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "job_work_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal jobWorkCharges = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "output_unit_cost", nullable = false, precision = 15, scale = 2)
    private BigDecimal outputUnitCost = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "quality_status", nullable = false, length = 20)
    private String qualityStatus = "PASSED";

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    @Column(name = "remarks", length = 300)
    private String remarks;

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public JobWorkOrder getJobWorkOrder() { return jobWorkOrder; }
    public void setJobWorkOrder(JobWorkOrder jobWorkOrder) { this.jobWorkOrder = jobWorkOrder; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }
    public Warehouse getToWarehouse() { return toWarehouse; }
    public void setToWarehouse(Warehouse toWarehouse) { this.toWarehouse = toWarehouse; }
    public Warehouse getByproductWarehouse() { return byproductWarehouse; }
    public void setByproductWarehouse(Warehouse byproductWarehouse) { this.byproductWarehouse = byproductWarehouse; }
    public BigDecimal getOutputQty() { return outputQty; }
    public void setOutputQty(BigDecimal outputQty) { this.outputQty = ScaleConstants.weight(outputQty); }
    public BigDecimal getReturnedScrapQty() { return returnedScrapQty; }
    public void setReturnedScrapQty(BigDecimal returnedScrapQty) { this.returnedScrapQty = ScaleConstants.weight(returnedScrapQty); }
    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal rejectedQty) { this.rejectedQty = ScaleConstants.weight(rejectedQty); }
    public BigDecimal getProcessLossQty() { return processLossQty; }
    public void setProcessLossQty(BigDecimal processLossQty) { this.processLossQty = ScaleConstants.weight(processLossQty); }
    public BigDecimal getJobWorkCharges() { return jobWorkCharges; }
    public void setJobWorkCharges(BigDecimal jobWorkCharges) { this.jobWorkCharges = ScaleConstants.money(jobWorkCharges); }
    public BigDecimal getOutputUnitCost() { return outputUnitCost; }
    public void setOutputUnitCost(BigDecimal outputUnitCost) { this.outputUnitCost = ScaleConstants.money(outputUnitCost); }
    public String getQualityStatus() { return qualityStatus; }
    public void setQualityStatus(String qualityStatus) { this.qualityStatus = qualityStatus; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
