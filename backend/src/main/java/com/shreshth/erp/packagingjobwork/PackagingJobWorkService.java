package com.shreshth.erp.packagingjobwork;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.accounting.AccountingSeedService;
import com.shreshth.erp.accounting.AccountingService;
import com.shreshth.erp.accounting.JournalEntry;
import com.shreshth.erp.accounting.SystemAccountRole;
import com.shreshth.erp.approvals.ApprovalService;
import com.shreshth.erp.approvals.ApprovalType;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.*;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.ItemType;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.packing.PackingReconciler;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class PackagingJobWorkService {

    private final PackagingJobWorkOrderRepository orderRepository;
    private final PackagingJobWorkIssueRepository issueRepository;
    private final PackagingJobWorkReceiptRepository receiptRepository;
    private final FarmerRepository contractorRepository;
    private final WarehouseRepository warehouseRepository;
    private final SkuRepository skuRepository;
    private final InventoryService inventoryService;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final ApprovalService approvalService;
    private final AuditService auditService;

    public PackagingJobWorkService(
            PackagingJobWorkOrderRepository orderRepository,
            PackagingJobWorkIssueRepository issueRepository,
            PackagingJobWorkReceiptRepository receiptRepository,
            FarmerRepository contractorRepository,
            WarehouseRepository warehouseRepository,
            SkuRepository skuRepository,
            InventoryService inventoryService,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            ApprovalService approvalService,
            AuditService auditService
    ) {
        this.orderRepository = orderRepository;
        this.issueRepository = issueRepository;
        this.receiptRepository = receiptRepository;
        this.contractorRepository = contractorRepository;
        this.warehouseRepository = warehouseRepository;
        this.skuRepository = skuRepository;
        this.inventoryService = inventoryService;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.approvalService = approvalService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PackagingJobWorkDtos.PackagingJobWorkOrderDto> list(String status, Pageable pageable) {
        Specification<PackagingJobWorkOrder> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (status != null && !status.isBlank()) {
            spec = spec.and((r, _, cb) -> cb.equal(r.get("status"), status.trim().toUpperCase()));
        }
        return PageResponse.from(orderRepository.findAll(spec, pageable).map(PackagingJobWorkService::toDto));
    }

    @Transactional(readOnly = true)
    public PackagingJobWorkDtos.PackagingJobWorkOrderDto get(UUID id) {
        return toDto(findOrThrow(id));
    }

    @Transactional
    public PackagingJobWorkDtos.PackagingJobWorkOrderDto create(PackagingJobWorkDtos.CreatePackagingJobWorkRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Farmer contractor = contractorRepository.findById(request.contractorId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Packaging contractor not found"));
        Warehouse virtualWh = warehouseRepository.findById(request.virtualWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Virtual job-worker warehouse not found"));
        if (virtualWh.getWarehouseType() != WarehouseType.VIRTUAL_JOB_WORKER) {
            throw new DomainException.BusinessRuleViolationException("Outsourced packaging warehouse must be VIRTUAL_JOB_WORKER");
        }
        Sku bulkSku = skuRepository.findById(request.bulkSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Bulk SKU not found"));
        Sku targetSku = skuRepository.findById(request.targetSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Target packed SKU not found"));
        if (targetSku.getPackWeightKg() == null || targetSku.getPackWeightKg().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Target SKU must have positive packWeightKg");
        }
        if (targetSku.getProduct().getItemType() != ItemType.FINISHED_GOOD) {
            throw new DomainException.BusinessRuleViolationException("Target SKU must be a FINISHED_GOOD product");
        }

        PackagingJobWorkOrder order = new PackagingJobWorkOrder();
        order.setOrderNo("PJW-" + request.orderDate().getYear() + "-"
                + String.format("%05d", orderRepository.countByTenantId(tenantId) + 1));
        order.setOrderDate(request.orderDate());
        order.setExpectedReturnDate(request.expectedReturnDate());
        order.setContractor(contractor);
        order.setVirtualWarehouse(virtualWh);
        order.setBulkSku(bulkSku);
        order.setTargetSku(targetSku);
        order.setPackWeightKg(targetSku.getPackWeightKg());
        order.setPlannedBulkKg(request.plannedBulkKg());
        order.setRatePerPack(request.ratePerPack());
        order.setStatus("OPEN");
        order.setRemarks(request.remarks());

        PackagingJobWorkOrder saved = orderRepository.saveAndFlush(order);
        PackagingJobWorkDtos.PackagingJobWorkOrderDto dto = toDto(saved);
        auditService.record("PackagingJobWorkOrder", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created outsourced packaging order " + saved.getOrderNo());
        return dto;
    }

    @Transactional
    public PackagingJobWorkDtos.PackagingJobWorkOrderDto issueMaterials(
            UUID orderId,
            PackagingJobWorkDtos.IssuePackagingJobWorkRequest request
    ) {
        PackagingJobWorkOrder order = findOrThrow(orderId);
        if ("RECONCILED".equals(order.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("Packaging job-work order is already reconciled");
        }

        Warehouse bulkFromWh = warehouseRepository.findById(request.bulkFromWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Bulk source warehouse not found"));
        if (bulkFromWh.getId().equals(order.getVirtualWarehouse().getId())) {
            throw new DomainException.BusinessRuleViolationException("Source warehouse cannot be the virtual job-worker location");
        }

        long nextChallanSeq = issueRepository.countByTenantId(order.getTenantId()) + 1;
        BigDecimal bulkQty = ScaleConstants.weight(request.bulkQtyKg());
        nextChallanSeq = transferToVirtualWarehouse(
                order, "BULK", order.getBulkSku(), bulkFromWh, bulkQty, request.issueDate(), nextChallanSeq, true);
        order.setBulkSentKg(order.getBulkSentKg().add(bulkQty));

        if (request.packagingSkuId() != null && request.packagingUnits() != null
                && request.packagingUnits().compareTo(BigDecimal.ZERO) > 0) {
            if (request.packagingFromWarehouseId() == null) {
                throw new DomainException.BusinessRuleViolationException("Packaging source warehouse is required when issuing pouches/bags");
            }
            Sku pkgSku = skuRepository.findById(request.packagingSkuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Packaging SKU not found"));
            Warehouse pkgFromWh = warehouseRepository.findById(request.packagingFromWarehouseId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Packaging source warehouse not found"));
            BigDecimal pkgUnits = ScaleConstants.weight(request.packagingUnits());
            transferToVirtualWarehouse(
                    order, "PACKAGING", pkgSku, pkgFromWh, pkgUnits, request.issueDate(), nextChallanSeq, false);
            order.setPackagingSentUnits(order.getPackagingSentUnits().add(pkgUnits));
        }

        if ("OPEN".equals(order.getStatus())) {
            order.setStatus("ISSUED");
        }
        PackagingJobWorkOrder saved = orderRepository.saveAndFlush(order);
        PackagingJobWorkDtos.PackagingJobWorkOrderDto dto = toDto(saved);
        auditService.record("PackagingJobWorkOrder", saved.getId().toString(), AuditAction.UPDATE, null, dto,
                "Issued " + bulkQty + " kg bulk to packaging contractor on " + saved.getOrderNo());
        return dto;
    }

    @Transactional
    public PackagingJobWorkDtos.PackagingJobWorkOrderDto receiveAndReconcile(
            UUID orderId,
            PackagingJobWorkDtos.ReceivePackagingJobWorkRequest request
    ) {
        PackagingJobWorkOrder order = findOrThrow(orderId);
        if ("OPEN".equals(order.getStatus()) || order.getBulkSentKg().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Bulk must be issued before recording packed receipt");
        }
        if ("RECONCILED".equals(order.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("Packaging job-work order is already reconciled");
        }

        Warehouse fgWh = warehouseRepository.findById(request.fgWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("FG warehouse not found"));

        BigDecimal remainingBulkAtContractor = bulkBalanceAtContractor(order);
        BigDecimal returnedBulk = ScaleConstants.weight(request.returnedBulkKg() != null ? request.returnedBulkKg() : BigDecimal.ZERO);
        PackingReconciler.ReconciliationResult bulkRec = PackingReconciler.reconcileBulk(
                remainingBulkAtContractor, order.getPackWeightKg(), request.packsReceived(), returnedBulk);

        BigDecimal equivalentKg = bulkRec.packedEquivalentKg();
        BigDecimal lossKg = request.reconcileFinal()
                ? bulkRec.packingLossKg()
                : ScaleConstants.weight(BigDecimal.ZERO);
        BigDecimal totalBulkReconciled = ScaleConstants.weight(equivalentKg.add(returnedBulk).add(lossKg));

        if (returnedBulk.compareTo(BigDecimal.ZERO) > 0 && request.bulkReturnWarehouseId() == null) {
            throw new DomainException.BusinessRuleViolationException("Bulk return warehouse is required when bulk is returned unused");
        }
        Warehouse bulkReturnWh = request.bulkReturnWarehouseId() != null
                ? warehouseRepository.findById(request.bulkReturnWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Bulk return warehouse not found"))
                : null;

        List<InventoryDtos.ConsumedBatchSlice> virtualBulkSlices = inventoryService.consumeFifo(
                order.getBulkSku().getId(),
                order.getVirtualWarehouse().getId(),
                totalBulkReconciled,
                request.receiptDate(),
                StockTxType.JOBWORK_RECEIPT,
                "PackagingJobWorkOrder",
                order.getId(),
                "Reconciled bulk from packaging contractor " + order.getOrderNo(),
                false
        );
        BigDecimal consumedBulkCost = virtualBulkSlices.stream()
                .map(InventoryDtos.ConsumedBatchSlice::totalCost)
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);

        BigDecimal returnedBulkCost = ScaleConstants.money(BigDecimal.ZERO);
        if (returnedBulk.compareTo(BigDecimal.ZERO) > 0 && bulkReturnWh != null) {
            BigDecimal avgBulkCost = ScaleConstants.money(
                    consumedBulkCost.divide(totalBulkReconciled, ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE));
            returnedBulkCost = ScaleConstants.money(returnedBulk.multiply(avgBulkCost));
            inventoryService.receiveBatch(
                    order.getOrderNo() + "-BULKRET",
                    order.getBulkSku(),
                    bulkReturnWh,
                    null,
                    "PackagingJobWorkReturn",
                    order.getId(),
                    request.receiptDate(),
                    request.receiptDate(),
                    null,
                    returnedBulk,
                    0,
                    avgBulkCost,
                    null,
                    QualityStatus.RELEASED,
                    StockTxType.JOBWORK_RECEIPT,
                    "Returned unused bulk from " + order.getOrderNo()
            );
        }
        BigDecimal netBulkCost = ScaleConstants.money(consumedBulkCost.subtract(returnedBulkCost).max(BigDecimal.ZERO));

        // Reconcile packaging consumables if tracked
        BigDecimal returnedPkg = ScaleConstants.weight(request.returnedPkgQty() != null ? request.returnedPkgQty() : BigDecimal.ZERO);
        BigDecimal damagedPkg = ScaleConstants.weight(request.damagedPkgQty() != null ? request.damagedPkgQty() : BigDecimal.ZERO);
        BigDecimal netPkgCost = ScaleConstants.money(BigDecimal.ZERO);
        Sku pkgSku = request.packagingSkuId() != null
                ? skuRepository.findById(request.packagingSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Packaging SKU not found"))
                : null;
        Warehouse pkgReturnWh = request.packagingReturnWarehouseId() != null
                ? warehouseRepository.findById(request.packagingReturnWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Packaging return warehouse not found"))
                : null;

        if (pkgSku != null) {
            BigDecimal pkgReconciled = ScaleConstants.weight(
                    BigDecimal.valueOf(request.packsReceived()).add(returnedPkg).add(damagedPkg));
            BigDecimal remainingPkgAtContractor = packagingBalanceAtContractor(order);
            if (pkgReconciled.compareTo(remainingPkgAtContractor) > 0) {
                throw new DomainException.BusinessRuleViolationException(
                        "Packaging units accounted (" + pkgReconciled + ") exceed balance held by contractor (" + remainingPkgAtContractor + ")");
            }
            if (pkgReconciled.compareTo(BigDecimal.ZERO) > 0) {
                List<InventoryDtos.ConsumedBatchSlice> virtualPkgSlices = inventoryService.consumeFifo(
                        pkgSku.getId(),
                        order.getVirtualWarehouse().getId(),
                        pkgReconciled,
                        request.receiptDate(),
                        StockTxType.JOBWORK_RECEIPT,
                        "PackagingJobWorkOrder",
                        order.getId(),
                        "Reconciled packaging consumables on " + order.getOrderNo(),
                        false
                );
                BigDecimal consumedPkgCost = virtualPkgSlices.stream()
                        .map(InventoryDtos.ConsumedBatchSlice::totalCost)
                        .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);
                BigDecimal returnedPkgCost = ScaleConstants.money(BigDecimal.ZERO);
                if (returnedPkg.compareTo(BigDecimal.ZERO) > 0) {
                    if (pkgReturnWh == null) {
                        throw new DomainException.BusinessRuleViolationException("Packaging return warehouse is required for returned pouches/bags");
                    }
                    BigDecimal avgPkgCost = ScaleConstants.money(
                            consumedPkgCost.divide(pkgReconciled, ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE));
                    returnedPkgCost = ScaleConstants.money(returnedPkg.multiply(avgPkgCost));
                    inventoryService.receiveBatch(
                            order.getOrderNo() + "-PKGRET",
                            pkgSku,
                            pkgReturnWh,
                            null,
                            "PackagingJobWorkReturn",
                            order.getId(),
                            request.receiptDate(),
                            request.receiptDate(),
                            null,
                            returnedPkg,
                            0,
                            avgPkgCost,
                            null,
                            QualityStatus.RELEASED,
                            StockTxType.JOBWORK_RECEIPT,
                            "Returned unused packaging from " + order.getOrderNo()
                    );
                }
                netPkgCost = ScaleConstants.money(consumedPkgCost.subtract(returnedPkgCost).max(BigDecimal.ZERO));
            }
        }

        BigDecimal charges = request.jobWorkChargesOverride() != null
                ? ScaleConstants.money(request.jobWorkChargesOverride())
                : ScaleConstants.money(order.getRatePerPack().multiply(BigDecimal.valueOf(request.packsReceived())));

        BigDecimal totalOutputValue = ScaleConstants.money(netBulkCost.add(netPkgCost).add(charges));
        BigDecimal fgUnitCostPerKg = equivalentKg.compareTo(BigDecimal.ZERO) > 0
                ? ScaleConstants.money(totalOutputValue.divide(equivalentKg, ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE))
                : ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal costPerPack = request.packsReceived() > 0
                ? ScaleConstants.money(totalOutputValue.divide(BigDecimal.valueOf(request.packsReceived()), ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE))
                : ScaleConstants.money(BigDecimal.ZERO);

        String receiptNo = "PJR-" + request.receiptDate().getYear() + "-"
                + String.format("%05d", receiptRepository.countByTenantId(order.getTenantId()) + 1);
        QualityStatus batchQuality = InventoryService.parseQualityStatus(request.qualityStatus());
        LocalDate mfgDate = request.mfgDate() != null ? request.mfgDate() : request.receiptDate();
        LocalDate expiryDate = request.expiryDate();
        if (expiryDate == null && order.getTargetSku().getShelfLifeDays() != null) {
            expiryDate = mfgDate.plusDays(order.getTargetSku().getShelfLifeDays());
        }

        StockBatch outputBatch = null;
        if (request.packsReceived() > 0) {
            outputBatch = inventoryService.receiveBatch(
                    receiptNo,
                    order.getTargetSku(),
                    fgWh,
                    null,
                    "PackagingJobWorkReceipt",
                    order.getId(),
                    request.receiptDate(),
                    mfgDate,
                    expiryDate,
                    equivalentKg,
                    request.packsReceived(),
                    fgUnitCostPerKg,
                    null,
                    batchQuality,
                    StockTxType.JOBWORK_RECEIPT,
                    "Outsourced packed FG from " + order.getContractor().getName() + " (" + order.getOrderNo() + ")"
            );
        }

        UUID journalId = postReceiptJournal(order, request.receiptDate(), receiptNo, netBulkCost, netPkgCost, charges, totalOutputValue, request.packsReceived());

        PackagingJobWorkReceipt receipt = new PackagingJobWorkReceipt();
        receipt.setTenantId(order.getTenantId());
        receipt.setReceiptNo(receiptNo);
        receipt.setPkgJobWorkOrder(order);
        receipt.setReceiptDate(request.receiptDate());
        receipt.setFgWarehouse(fgWh);
        receipt.setBulkReturnWh(bulkReturnWh);
        receipt.setPkgReturnWh(pkgReturnWh);
        receipt.setPackagingSku(pkgSku);
        receipt.setPacksReceived(request.packsReceived());
        receipt.setEquivalentKg(equivalentKg);
        receipt.setReturnedBulkKg(returnedBulk);
        receipt.setReturnedPkgQty(returnedPkg);
        receipt.setDamagedPkgQty(damagedPkg);
        receipt.setProcessLossKg(lossKg);
        receipt.setJobWorkCharges(charges);
        receipt.setCostPerPack(costPerPack);
        receipt.setMfgDate(mfgDate);
        receipt.setExpiryDate(expiryDate);
        receipt.setQualityStatus(batchQuality == QualityStatus.RELEASED ? "PASSED" : batchQuality.name());
        receipt.setOutputBatch(outputBatch);
        receipt.setJournalEntryId(journalId);
        receipt.setRemarks(request.remarks());
        order.getReceipts().add(receipt);

        order.setReceivedPackCount(order.getReceivedPackCount() + request.packsReceived());
        order.setReceivedEquivalentKg(order.getReceivedEquivalentKg().add(equivalentKg));
        order.setReturnedBulkKg(order.getReturnedBulkKg().add(returnedBulk));
        order.setReturnedPkgUnits(order.getReturnedPkgUnits().add(returnedPkg));
        order.setDamagedPkgUnits(order.getDamagedPkgUnits().add(damagedPkg));
        order.setProcessLossKg(order.getProcessLossKg().add(lossKg));
        order.setTotalCharges(order.getTotalCharges().add(charges));

        BigDecimal remainingAfter = bulkBalanceAtContractor(order);
        order.setStatus(remainingAfter.compareTo(BigDecimal.ZERO) == 0 ? "RECONCILED" : "PARTIALLY_RECEIVED");

        PackagingJobWorkOrder saved = orderRepository.saveAndFlush(order);
        if (request.reconcileFinal() && bulkRec.lossAlert()) {
            approvalService.recordPending(
                    ApprovalType.PACKAGING_LOSS_OVERRIDE,
                    "PackagingJobWorkOrder",
                    saved.getId(),
                    saved.getOrderNo() + ": outsourced packing loss " + lossKg + " kg (" + bulkRec.lossPercent() + "%)"
            );
        }

        PackagingJobWorkDtos.PackagingJobWorkOrderDto dto = toDto(saved);
        auditService.record("PackagingJobWorkOrder", saved.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Recorded outsourced packing receipt " + receiptNo + " (remaining bulk=" + remainingAfter + " kg)");
        return dto;
    }

    private long transferToVirtualWarehouse(
            PackagingJobWorkOrder order,
            String materialType,
            Sku sku,
            Warehouse fromWh,
            BigDecimal qty,
            LocalDate issueDate,
            long nextChallanSeq,
            boolean preferFefo
    ) {
        List<InventoryDtos.ConsumedBatchSlice> slices = inventoryService.consumeFifo(
                sku.getId(),
                fromWh.getId(),
                qty,
                issueDate,
                StockTxType.JOBWORK_ISSUE,
                "PackagingJobWorkOrder",
                order.getId(),
                "Outsourced packing challan " + order.getOrderNo(),
                preferFefo
        );
        for (InventoryDtos.ConsumedBatchSlice slice : slices) {
            String challanNo = "PJC-" + issueDate.getYear() + "-" + String.format("%05d", nextChallanSeq++);
            StockBatch virtualBatch = inventoryService.receiveBatch(
                    slice.batch().getBatchNumber() + "-PJW",
                    sku,
                    order.getVirtualWarehouse(),
                    null,
                    "PackagingJobWorkIssue",
                    order.getId(),
                    issueDate,
                    slice.batch().getMfgDate(),
                    slice.batch().getExpiryDate(),
                    slice.quantityConsumed(),
                    0,
                    slice.unitCost(),
                    slice.batch().getMoisturePercent(),
                    QualityStatus.RELEASED,
                    StockTxType.JOBWORK_ISSUE,
                    "Held at packaging contractor " + order.getContractor().getName() + " (" + challanNo + ")"
            );

            PackagingJobWorkIssue issue = new PackagingJobWorkIssue();
            issue.setTenantId(order.getTenantId());
            issue.setPkgJobWorkOrder(order);
            issue.setChallanNo(challanNo);
            issue.setIssueDate(issueDate);
            issue.setMaterialType(materialType);
            issue.setFromWarehouse(fromWh);
            issue.setSourceBatch(slice.batch());
            issue.setVirtualBatch(virtualBatch);
            issue.setSku(sku);
            issue.setIssuedQty(slice.quantityConsumed());
            issue.setUnitCost(slice.unitCost());
            issue.setLineCost(slice.totalCost());
            order.getIssues().add(issue);
        }
        return nextChallanSeq;
    }

    private UUID postReceiptJournal(
            PackagingJobWorkOrder order, LocalDate date, String receiptNo,
            BigDecimal netBulkCost, BigDecimal netPkgCost, BigDecimal charges, BigDecimal totalOutputValue, int packs
    ) {
        if (totalOutputValue.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        var packedFgAcc = accountingSeedService.requireSystemAccount(
                packs > 0 ? SystemAccountRole.PACKED_FG_INVENTORY : SystemAccountRole.INVENTORY_ADJUSTMENT);
        var bulkFgAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.BULK_FG_INVENTORY);
        var pkgAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.PACKAGING_INVENTORY);
        var vendorPayableAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.VENDOR_PAYABLE);

        List<AccountingDtos.JournalLineCommand> lines = new ArrayList<>();
        lines.add(new AccountingDtos.JournalLineCommand(packedFgAcc.getId(), null, null,
                totalOutputValue, BigDecimal.ZERO, "Outsourced packed FG " + receiptNo));
        if (netBulkCost.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new AccountingDtos.JournalLineCommand(bulkFgAcc.getId(), null, null,
                    BigDecimal.ZERO, netBulkCost, "Bulk processed by contractor " + receiptNo));
        }
        if (netPkgCost.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new AccountingDtos.JournalLineCommand(pkgAcc.getId(), null, null,
                    BigDecimal.ZERO, netPkgCost, "Packaging pouches used by contractor " + receiptNo));
        }
        if (charges.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new AccountingDtos.JournalLineCommand(vendorPayableAcc.getId(), "VENDOR", order.getContractor().getId(),
                    BigDecimal.ZERO, charges, "Outsourced packing charges payable " + receiptNo));
        }
        JournalEntry je = accountingService.postJournal(
                date, "PKG_JOBWORK_RECEIPT", order.getId(),
                "Outsourced Packing Receipt " + receiptNo + " (" + order.getContractor().getName() + ")", lines);
        return je.getId();
    }

    private static BigDecimal bulkBalanceAtContractor(PackagingJobWorkOrder o) {
        return ScaleConstants.weight(o.getBulkSentKg()
                .subtract(o.getReceivedEquivalentKg())
                .subtract(o.getReturnedBulkKg())
                .subtract(o.getProcessLossKg()));
    }

    private static BigDecimal packagingBalanceAtContractor(PackagingJobWorkOrder o) {
        return ScaleConstants.weight(o.getPackagingSentUnits()
                .subtract(BigDecimal.valueOf(o.getReceivedPackCount()))
                .subtract(o.getReturnedPkgUnits())
                .subtract(o.getDamagedPkgUnits()));
    }

    private PackagingJobWorkOrder findOrThrow(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Outsourced packaging order not found"));
    }

    public static PackagingJobWorkDtos.PackagingJobWorkOrderDto toDto(PackagingJobWorkOrder o) {
        var issues = o.getIssues().stream()
                .map(i -> new PackagingJobWorkDtos.IssueDto(
                        i.getId(), i.getChallanNo(), i.getIssueDate(), i.getMaterialType(),
                        i.getFromWarehouse().getCode(), i.getSourceBatch().getBatchNumber(),
                        i.getSku().getCode(), i.getIssuedQty(), i.getUnitCost(), i.getLineCost()))
                .toList();
        var receipts = o.getReceipts().stream()
                .map(r -> new PackagingJobWorkDtos.ReceiptDto(
                        r.getId(), r.getReceiptNo(), r.getReceiptDate(), r.getFgWarehouse().getCode(),
                        r.getPacksReceived(), r.getEquivalentKg(), r.getReturnedBulkKg(),
                        r.getReturnedPkgQty(), r.getDamagedPkgQty(), r.getProcessLossKg(),
                        r.getJobWorkCharges(), r.getCostPerPack(), r.getQualityStatus(),
                        r.getOutputBatch() != null ? r.getOutputBatch().getId() : null, r.getRemarks()))
                .toList();
        return new PackagingJobWorkDtos.PackagingJobWorkOrderDto(
                o.getId(), o.getOrderNo(), o.getOrderDate(), o.getExpectedReturnDate(),
                o.getContractor().getId(), o.getContractor().getCode(), o.getContractor().getName(),
                o.getVirtualWarehouse().getId(), o.getVirtualWarehouse().getCode(),
                o.getBulkSku().getId(), o.getBulkSku().getCode(),
                o.getTargetSku().getId(), o.getTargetSku().getCode(), o.getTargetSku().getName(),
                o.getPackWeightKg(), o.getPlannedBulkKg(), o.getBulkSentKg(), o.getPackagingSentUnits(),
                o.getReceivedPackCount(), o.getReceivedEquivalentKg(),
                o.getReturnedBulkKg(), o.getReturnedPkgUnits(), o.getDamagedPkgUnits(), o.getProcessLossKg(),
                bulkBalanceAtContractor(o), packagingBalanceAtContractor(o),
                o.getRatePerPack(), o.getTotalCharges(), o.getStatus(), o.getRemarks(),
                issues, receipts
        );
    }
}
