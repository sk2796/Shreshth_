package com.shreshth.erp.packagingjobwork;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "packaging_jobwork_orders")
public class PackagingJobWorkOrder extends BaseTenantEntity {

    @Column(name = "order_no", nullable = false, length = 40)
    private String orderNo;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "expected_return_date")
    private LocalDate expectedReturnDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contractor_id", nullable = false)
    private Farmer contractor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "virtual_warehouse_id", nullable = false)
    private Warehouse virtualWarehouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bulk_sku_id", nullable = false)
    private Sku bulkSku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_sku_id", nullable = false)
    private Sku targetSku;

    @Column(name = "pack_weight_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal packWeightKg;

    @Column(name = "planned_bulk_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal plannedBulkKg;

    @Column(name = "bulk_sent_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal bulkSentKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "packaging_sent_units", nullable = false, precision = 15, scale = 3)
    private BigDecimal packagingSentUnits = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "received_pack_count", nullable = false)
    private int receivedPackCount = 0;

    @Column(name = "received_equivalent_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal receivedEquivalentKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "returned_bulk_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal returnedBulkKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "returned_pkg_units", nullable = false, precision = 15, scale = 3)
    private BigDecimal returnedPkgUnits = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "damaged_pkg_units", nullable = false, precision = 15, scale = 3)
    private BigDecimal damagedPkgUnits = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "process_loss_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal processLossKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "rate_per_pack", nullable = false, precision = 15, scale = 2)
    private BigDecimal ratePerPack = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "total_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCharges = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "status", nullable = false, length = 25)
    private String status = "OPEN";

    @Column(name = "remarks", length = 300)
    private String remarks;

    @OneToMany(mappedBy = "pkgJobWorkOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PackagingJobWorkIssue> issues = new ArrayList<>();

    @OneToMany(mappedBy = "pkgJobWorkOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PackagingJobWorkReceipt> receipts = new ArrayList<>();

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }
    public LocalDate getExpectedReturnDate() { return expectedReturnDate; }
    public void setExpectedReturnDate(LocalDate expectedReturnDate) { this.expectedReturnDate = expectedReturnDate; }
    public Farmer getContractor() { return contractor; }
    public void setContractor(Farmer contractor) { this.contractor = contractor; }
    public Warehouse getVirtualWarehouse() { return virtualWarehouse; }
    public void setVirtualWarehouse(Warehouse virtualWarehouse) { this.virtualWarehouse = virtualWarehouse; }
    public Sku getBulkSku() { return bulkSku; }
    public void setBulkSku(Sku bulkSku) { this.bulkSku = bulkSku; }
    public Sku getTargetSku() { return targetSku; }
    public void setTargetSku(Sku targetSku) { this.targetSku = targetSku; }
    public BigDecimal getPackWeightKg() { return packWeightKg; }
    public void setPackWeightKg(BigDecimal packWeightKg) { this.packWeightKg = ScaleConstants.weight(packWeightKg); }
    public BigDecimal getPlannedBulkKg() { return plannedBulkKg; }
    public void setPlannedBulkKg(BigDecimal plannedBulkKg) { this.plannedBulkKg = ScaleConstants.weight(plannedBulkKg); }
    public BigDecimal getBulkSentKg() { return bulkSentKg; }
    public void setBulkSentKg(BigDecimal bulkSentKg) { this.bulkSentKg = ScaleConstants.weight(bulkSentKg); }
    public BigDecimal getPackagingSentUnits() { return packagingSentUnits; }
    public void setPackagingSentUnits(BigDecimal packagingSentUnits) { this.packagingSentUnits = ScaleConstants.weight(packagingSentUnits); }
    public int getReceivedPackCount() { return receivedPackCount; }
    public void setReceivedPackCount(int receivedPackCount) { this.receivedPackCount = receivedPackCount; }
    public BigDecimal getReceivedEquivalentKg() { return receivedEquivalentKg; }
    public void setReceivedEquivalentKg(BigDecimal receivedEquivalentKg) { this.receivedEquivalentKg = ScaleConstants.weight(receivedEquivalentKg); }
    public BigDecimal getReturnedBulkKg() { return returnedBulkKg; }
    public void setReturnedBulkKg(BigDecimal returnedBulkKg) { this.returnedBulkKg = ScaleConstants.weight(returnedBulkKg); }
    public BigDecimal getReturnedPkgUnits() { return returnedPkgUnits; }
    public void setReturnedPkgUnits(BigDecimal returnedPkgUnits) { this.returnedPkgUnits = ScaleConstants.weight(returnedPkgUnits); }
    public BigDecimal getDamagedPkgUnits() { return damagedPkgUnits; }
    public void setDamagedPkgUnits(BigDecimal damagedPkgUnits) { this.damagedPkgUnits = ScaleConstants.weight(damagedPkgUnits); }
    public BigDecimal getProcessLossKg() { return processLossKg; }
    public void setProcessLossKg(BigDecimal processLossKg) { this.processLossKg = ScaleConstants.weight(processLossKg); }
    public BigDecimal getRatePerPack() { return ratePerPack; }
    public void setRatePerPack(BigDecimal ratePerPack) { this.ratePerPack = ScaleConstants.money(ratePerPack); }
    public BigDecimal getTotalCharges() { return totalCharges; }
    public void setTotalCharges(BigDecimal totalCharges) { this.totalCharges = ScaleConstants.money(totalCharges); }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<PackagingJobWorkIssue> getIssues() { return issues; }
    public void setIssues(List<PackagingJobWorkIssue> issues) { this.issues = issues; }
    public List<PackagingJobWorkReceipt> getReceipts() { return receipts; }
    public void setReceipts(List<PackagingJobWorkReceipt> receipts) { this.receipts = receipts; }
}
