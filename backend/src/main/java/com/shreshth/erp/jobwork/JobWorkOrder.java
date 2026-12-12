package com.shreshth.erp.jobwork;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Farmer;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "jobwork_orders")
public class JobWorkOrder extends BaseTenantEntity {

    @Column(name = "order_no", nullable = false, length = 40)
    private String orderNo;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "expected_return_date")
    private LocalDate expectedReturnDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_worker_id", nullable = false)
    private Farmer jobWorker;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "virtual_warehouse_id", nullable = false)
    private Warehouse virtualWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "input_sku_id", nullable = false)
    private Sku inputSku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "output_sku_id", nullable = false)
    private Sku outputSku;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "byproduct_sku_id")
    private Sku byproductSku;

    @Column(name = "planned_send_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal plannedSendKg;

    @Column(name = "sent_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal sentKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "received_output_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal receivedOutputKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "returned_scrap_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal returnedScrapKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "rejected_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal rejectedKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "process_loss_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal processLossKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "job_work_rate_per_kg", nullable = false, precision = 15, scale = 2)
    private BigDecimal jobWorkRatePerKg = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "total_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCharges = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "status", nullable = false, length = 25)
    private String status = "OPEN";

    @Column(name = "remarks", length = 300)
    private String remarks;

    @OneToMany(mappedBy = "jobWorkOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<JobWorkMaterialIssue> issues = new ArrayList<>();

    @OneToMany(mappedBy = "jobWorkOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<JobWorkReceipt> receipts = new ArrayList<>();

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }
    public LocalDate getExpectedReturnDate() { return expectedReturnDate; }
    public void setExpectedReturnDate(LocalDate expectedReturnDate) { this.expectedReturnDate = expectedReturnDate; }
    public Farmer getJobWorker() { return jobWorker; }
    public void setJobWorker(Farmer jobWorker) { this.jobWorker = jobWorker; }
    public Warehouse getVirtualWarehouse() { return virtualWarehouse; }
    public void setVirtualWarehouse(Warehouse virtualWarehouse) { this.virtualWarehouse = virtualWarehouse; }
    public Sku getInputSku() { return inputSku; }
    public void setInputSku(Sku inputSku) { this.inputSku = inputSku; }
    public Sku getOutputSku() { return outputSku; }
    public void setOutputSku(Sku outputSku) { this.outputSku = outputSku; }
    public Sku getByproductSku() { return byproductSku; }
    public void setByproductSku(Sku byproductSku) { this.byproductSku = byproductSku; }
    public BigDecimal getPlannedSendKg() { return plannedSendKg; }
    public void setPlannedSendKg(BigDecimal plannedSendKg) { this.plannedSendKg = ScaleConstants.weight(plannedSendKg); }
    public BigDecimal getSentKg() { return sentKg; }
    public void setSentKg(BigDecimal sentKg) { this.sentKg = ScaleConstants.weight(sentKg); }
    public BigDecimal getReceivedOutputKg() { return receivedOutputKg; }
    public void setReceivedOutputKg(BigDecimal receivedOutputKg) { this.receivedOutputKg = ScaleConstants.weight(receivedOutputKg); }
    public BigDecimal getReturnedScrapKg() { return returnedScrapKg; }
    public void setReturnedScrapKg(BigDecimal returnedScrapKg) { this.returnedScrapKg = ScaleConstants.weight(returnedScrapKg); }
    public BigDecimal getRejectedKg() { return rejectedKg; }
    public void setRejectedKg(BigDecimal rejectedKg) { this.rejectedKg = ScaleConstants.weight(rejectedKg); }
    public BigDecimal getProcessLossKg() { return processLossKg; }
    public void setProcessLossKg(BigDecimal processLossKg) { this.processLossKg = ScaleConstants.weight(processLossKg); }
    public BigDecimal getJobWorkRatePerKg() { return jobWorkRatePerKg; }
    public void setJobWorkRatePerKg(BigDecimal jobWorkRatePerKg) { this.jobWorkRatePerKg = ScaleConstants.money(jobWorkRatePerKg); }
    public BigDecimal getTotalCharges() { return totalCharges; }
    public void setTotalCharges(BigDecimal totalCharges) { this.totalCharges = ScaleConstants.money(totalCharges); }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<JobWorkMaterialIssue> getIssues() { return issues; }
    public void setIssues(List<JobWorkMaterialIssue> issues) { this.issues = issues; }
    public List<JobWorkReceipt> getReceipts() { return receipts; }
    public void setReceipts(List<JobWorkReceipt> receipts) { this.receipts = receipts; }
}
