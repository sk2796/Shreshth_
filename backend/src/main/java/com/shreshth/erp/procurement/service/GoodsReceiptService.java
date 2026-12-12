package com.shreshth.erp.procurement.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.QualityStatus;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.StorageLocation;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.StorageLocationRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.entity.GoodsReceipt;
import com.shreshth.erp.procurement.entity.GoodsReceiptLine;
import com.shreshth.erp.procurement.entity.PurchaseOrder;
import com.shreshth.erp.procurement.entity.PurchaseOrderLine;
import com.shreshth.erp.procurement.repository.GoodsReceiptRepository;
import com.shreshth.erp.procurement.repository.PurchaseOrderRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class GoodsReceiptService {

    private final GoodsReceiptRepository grnRepository;
    private final PurchaseOrderRepository poRepository;
    private final FarmerRepository vendorRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository locationRepository;
    private final SkuRepository skuRepository;
    private final InventoryService inventoryService;
    private final AuditService auditService;

    public GoodsReceiptService(
            GoodsReceiptRepository grnRepository,
            PurchaseOrderRepository poRepository,
            FarmerRepository vendorRepository,
            WarehouseRepository warehouseRepository,
            StorageLocationRepository locationRepository,
            SkuRepository skuRepository,
            InventoryService inventoryService,
            AuditService auditService
    ) {
        this.grnRepository = grnRepository;
        this.poRepository = poRepository;
        this.vendorRepository = vendorRepository;
        this.warehouseRepository = warehouseRepository;
        this.locationRepository = locationRepository;
        this.skuRepository = skuRepository;
        this.inventoryService = inventoryService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProcurementDtos.GrnDto> list(Pageable pageable) {
        return PageResponse.from(grnRepository.findAll(pageable).map(GoodsReceiptService::toDto));
    }

    @Transactional(readOnly = true)
    public ProcurementDtos.GrnDto get(UUID id) {
        return toDto(grnRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("GRN not found")));
    }

    @Transactional
    public ProcurementDtos.GrnDto create(ProcurementDtos.GrnRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Farmer vendor = vendorRepository.findById(request.vendorId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Vendor not found"));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));
        StorageLocation location = request.storageLocationId() != null
                ? locationRepository.findById(request.storageLocationId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Storage location not found"))
                : null;
        PurchaseOrder po = request.poId() != null
                ? poRepository.findById(request.poId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("PO not found"))
                : null;

        long seq = grnRepository.countByTenantId(tenantId) + 1;
        String grnNo = "GRN-" + request.receiptDate().getYear() + "-" + String.format("%05d", seq);

        GoodsReceipt grn = new GoodsReceipt();
        grn.setGrnNo(grnNo);
        grn.setReceiptDate(request.receiptDate());
        grn.setVendor(vendor);
        grn.setPurchaseOrder(po);
        grn.setWarehouse(warehouse);
        grn.setStorageLocation(location);
        grn.setVehicleNo(request.vehicleNo());
        grn.setWeighbridgeSlipNo(request.weighbridgeSlipNo());
        grn.setStatus("DRAFT");
        grn.setQcStatus("PENDING");
        grn.setRemarks(request.remarks());

        int lineNo = 1;
        for (ProcurementDtos.GrnLineRequest lr : request.lines()) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found: " + lr.skuId()));

            BigDecimal receivedQty = resolveReceivedQty(lr);
            BigDecimal rejectedQty = ScaleConstants.weight(lr.rejectedQty() != null ? lr.rejectedQty() : BigDecimal.ZERO);
            if (rejectedQty.compareTo(receivedQty) > 0) {
                throw new DomainException.BusinessRuleViolationException("Rejected quantity cannot exceed received quantity");
            }
            BigDecimal acceptedQty = receivedQty.subtract(rejectedQty);

            PurchaseOrderLine poLine = null;
            if (lr.poLineId() != null) {
                poLine = findPoLine(po, lr.poLineId());
            }

            String batchNo = (lr.batchNumber() != null && !lr.batchNumber().isBlank())
                    ? lr.batchNumber().trim().toUpperCase()
                    : "LOT-" + grnNo + "-" + lineNo;
            lineNo++;

            GoodsReceiptLine line = new GoodsReceiptLine();
            line.setTenantId(tenantId);
            line.setGoodsReceipt(grn);
            line.setPoLine(poLine);
            line.setSku(sku);
            line.setBagCount(lr.bagCount());
            line.setGrossWeightKg(lr.grossWeightKg());
            line.setTareWeightKg(lr.tareWeightKg());
            line.setReceivedQty(receivedQty);
            line.setAcceptedQty(acceptedQty);
            line.setRejectedQty(rejectedQty);
            line.setUnitRate(lr.unitRate());
            line.setMoisturePercent(lr.moisturePercent());
            line.setForeignMatterPercent(lr.foreignMatterPercent());
            line.setBatchNumber(batchNo);
            line.setExpiryDate(lr.expiryDate());
            line.setQcLineStatus(acceptedQty.compareTo(BigDecimal.ZERO) == 0 ? "REJECTED" : "PASSED");
            grn.getLines().add(line);
        }

        GoodsReceipt saved = grnRepository.save(grn);
        ProcurementDtos.GrnDto dto = toDto(saved);
        auditService.record("GoodsReceipt", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created GRN " + grnNo);
        return dto;
    }

    @Transactional
    public ProcurementDtos.GrnDto postAndInspect(UUID id, ProcurementDtos.GrnPostQcRequest request) {
        GoodsReceipt grn = grnRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("GRN not found"));
        if (!"DRAFT".equals(grn.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("GRN is already " + grn.getStatus());
        }

        String qcStatus = request.qcStatus().trim().toUpperCase();
        QualityStatus batchQuality = switch (qcStatus) {
            case "PASSED" -> QualityStatus.RELEASED;
            case "HOLD" -> QualityStatus.HOLD;
            case "REJECTED" -> QualityStatus.REJECTED;
            default -> throw new DomainException.BusinessRuleViolationException(
                    "Invalid qcStatus (expected PASSED, HOLD, or REJECTED): " + qcStatus);
        };

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        grn.setQcStatus(qcStatus);
        grn.setQcCheckedBy(auth != null ? auth.getName() : "system");
        grn.setQcCheckedAt(Instant.now());
        grn.setQcRemarks(request.qcRemarks());
        grn.setStatus("POSTED");

        for (GoodsReceiptLine line : grn.getLines()) {
            if (batchQuality == QualityStatus.REJECTED) {
                line.setQcLineStatus("REJECTED");
                line.setRejectedQty(line.getReceivedQty());
                line.setAcceptedQty(ScaleConstants.weight(BigDecimal.ZERO));
            } else {
                line.setQcLineStatus(qcStatus);
                if (line.getAcceptedQty().compareTo(BigDecimal.ZERO) > 0) {
                    inventoryService.receiveBatch(
                            line.getBatchNumber(),
                            line.getSku(),
                            grn.getWarehouse(),
                            grn.getStorageLocation(),
                            "GoodsReceipt",
                            grn.getId(),
                            grn.getReceiptDate(),
                            null,
                            line.getExpiryDate(),
                            line.getAcceptedQty(),
                            line.getBagCount() != null ? line.getBagCount() : 0,
                            line.getUnitRate(),
                            line.getMoisturePercent(),
                            batchQuality,
                            StockTxType.PURCHASE_GRN,
                            "GRN " + grn.getGrnNo() + " from " + grn.getVendor().getName()
                    );
                }
            }

            if (line.getPoLine() != null && line.getAcceptedQty().compareTo(BigDecimal.ZERO) > 0) {
                PurchaseOrderLine poLine = line.getPoLine();
                poLine.setReceivedQty(poLine.getReceivedQty().add(line.getAcceptedQty()));
            }
        }

        if (grn.getPurchaseOrder() != null) {
            PurchaseOrder po = grn.getPurchaseOrder();
            boolean allReceived = po.getLines().stream()
                    .allMatch(l -> l.getReceivedQty().compareTo(l.getOrderedQty()) >= 0);
            po.setStatus(allReceived ? "RECEIVED" : "PARTIALLY_RECEIVED");
            poRepository.save(po);
        }

        GoodsReceipt saved = grnRepository.save(grn);
        ProcurementDtos.GrnDto dto = toDto(saved);
        auditService.record("GoodsReceipt", saved.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Posted GRN " + saved.getGrnNo() + " (QC=" + qcStatus + ")");
        return dto;
    }

    private static BigDecimal resolveReceivedQty(ProcurementDtos.GrnLineRequest lr) {
        if (lr.grossWeightKg() != null && lr.tareWeightKg() != null) {
            BigDecimal net = ScaleConstants.weight(lr.grossWeightKg().subtract(lr.tareWeightKg()));
            if (net.compareTo(BigDecimal.ZERO) <= 0) {
                throw new DomainException.BusinessRuleViolationException("Gross weighbridge weight must exceed tare weight");
            }
            return net;
        }
        if (lr.receivedQty() == null || lr.receivedQty().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Provide either gross/tare weights or receivedQty > 0");
        }
        return ScaleConstants.weight(lr.receivedQty());
    }

    private static PurchaseOrderLine findPoLine(PurchaseOrder po, UUID poLineId) {
        if (po == null) {
            throw new DomainException.BusinessRuleViolationException("poId is required when linking poLineId");
        }
        return po.getLines().stream()
                .filter(l -> l.getId().equals(poLineId))
                .findFirst()
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("PO line not found on specified PO"));
    }

    public static ProcurementDtos.GrnDto toDto(GoodsReceipt g) {
        var lines = g.getLines().stream()
                .map(l -> new ProcurementDtos.GrnLineDto(
                        l.getId(),
                        l.getPoLine() != null ? l.getPoLine().getId() : null,
                        l.getSku().getId(), l.getSku().getCode(), l.getSku().getName(),
                        l.getBagCount(), l.getGrossWeightKg(), l.getTareWeightKg(),
                        l.getReceivedQty(), l.getAcceptedQty(), l.getRejectedQty(),
                        l.getInvoicedQty(), l.getUnitRate(),
                        l.getMoisturePercent(), l.getForeignMatterPercent(),
                        l.getBatchNumber(), l.getExpiryDate(), l.getQcLineStatus()
                ))
                .toList();
        return new ProcurementDtos.GrnDto(
                g.getId(), g.getGrnNo(), g.getReceiptDate(),
                g.getVendor().getId(), g.getVendor().getCode(), g.getVendor().getName(),
                g.getPurchaseOrder() != null ? g.getPurchaseOrder().getId() : null,
                g.getPurchaseOrder() != null ? g.getPurchaseOrder().getPoNo() : null,
                g.getWarehouse().getId(), g.getWarehouse().getCode(),
                g.getStorageLocation() != null ? g.getStorageLocation().getId() : null,
                g.getStorageLocation() != null ? g.getStorageLocation().getCode() : null,
                g.getVehicleNo(), g.getWeighbridgeSlipNo(),
                g.getStatus(), g.getQcStatus(), g.getQcCheckedBy(), g.getQcCheckedAt(),
                g.getQcRemarks(), g.getRemarks(), lines
        );
    }
}
