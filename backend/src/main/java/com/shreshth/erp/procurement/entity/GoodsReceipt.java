package com.shreshth.erp.procurement.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.StorageLocation;
import com.shreshth.erp.masters.entity.Warehouse;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "goods_receipts")
public class GoodsReceipt extends BaseTenantEntity {

    @Column(name = "grn_no", nullable = false, length = 40)
    private String grnNo;

    @Column(name = "receipt_date", nullable = false)
    private LocalDate receiptDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Farmer vendor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "po_id")
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "storage_location_id")
    private StorageLocation storageLocation;

    @Column(name = "vehicle_no", length = 30)
    private String vehicleNo;

    @Column(name = "weighbridge_slip_no", length = 50)
    private String weighbridgeSlipNo;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "DRAFT";

    @Column(name = "qc_status", nullable = false, length = 20)
    private String qcStatus = "PENDING";

    @Column(name = "qc_checked_by", length = 120)
    private String qcCheckedBy;

    @Column(name = "qc_checked_at")
    private Instant qcCheckedAt;

    @Column(name = "qc_remarks", length = 300)
    private String qcRemarks;

    @Column(name = "remarks", length = 300)
    private String remarks;

    @OneToMany(mappedBy = "goodsReceipt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<GoodsReceiptLine> lines = new ArrayList<>();

    public String getGrnNo() { return grnNo; }
    public void setGrnNo(String grnNo) { this.grnNo = grnNo; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }
    public Farmer getVendor() { return vendor; }
    public void setVendor(Farmer vendor) { this.vendor = vendor; }
    public PurchaseOrder getPurchaseOrder() { return purchaseOrder; }
    public void setPurchaseOrder(PurchaseOrder purchaseOrder) { this.purchaseOrder = purchaseOrder; }
    public Warehouse getWarehouse() { return warehouse; }
    public void setWarehouse(Warehouse warehouse) { this.warehouse = warehouse; }
    public StorageLocation getStorageLocation() { return storageLocation; }
    public void setStorageLocation(StorageLocation storageLocation) { this.storageLocation = storageLocation; }
    public String getVehicleNo() { return vehicleNo; }
    public void setVehicleNo(String vehicleNo) { this.vehicleNo = vehicleNo; }
    public String getWeighbridgeSlipNo() { return weighbridgeSlipNo; }
    public void setWeighbridgeSlipNo(String weighbridgeSlipNo) { this.weighbridgeSlipNo = weighbridgeSlipNo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getQcStatus() { return qcStatus; }
    public void setQcStatus(String qcStatus) { this.qcStatus = qcStatus; }
    public String getQcCheckedBy() { return qcCheckedBy; }
    public void setQcCheckedBy(String qcCheckedBy) { this.qcCheckedBy = qcCheckedBy; }
    public Instant getQcCheckedAt() { return qcCheckedAt; }
    public void setQcCheckedAt(Instant qcCheckedAt) { this.qcCheckedAt = qcCheckedAt; }
    public String getQcRemarks() { return qcRemarks; }
    public void setQcRemarks(String qcRemarks) { this.qcRemarks = qcRemarks; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<GoodsReceiptLine> getLines() { return lines; }
    public void setLines(List<GoodsReceiptLine> lines) { this.lines = lines; }
}
