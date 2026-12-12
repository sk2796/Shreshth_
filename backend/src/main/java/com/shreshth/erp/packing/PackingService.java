package com.shreshth.erp.packing;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.accounting.AccountingSeedService;
import com.shreshth.erp.accounting.AccountingService;
import com.shreshth.erp.accounting.JournalEntry;
import com.shreshth.erp.accounting.SystemAccountRole;
import com.shreshth.erp.approvals.ApprovalService;
import com.shreshth.erp.approvals.ApprovalType;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.boms.Bom;
import com.shreshth.erp.boms.BomRepository;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.*;
import com.shreshth.erp.masters.entity.ItemType;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.production.ProductionOrder;
import com.shreshth.erp.production.ProductionOrderRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PackingService {

    private final PackingOrderRepository orderRepository;
    private final ProductionOrderRepository productionOrderRepository;
    private final StockBatchRepository stockBatchRepository;
    private final BomRepository bomRepository;
    private final SkuRepository skuRepository;
    private final WarehouseRepository warehouseRepository;
    private final InventoryService inventoryService;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final ApprovalService approvalService;
    private final AuditService auditService;

    public PackingService(
            PackingOrderRepository orderRepository,
            ProductionOrderRepository productionOrderRepository,
            StockBatchRepository stockBatchRepository,
            BomRepository bomRepository,
            SkuRepository skuRepository,
            WarehouseRepository warehouseRepository,
            InventoryService inventoryService,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            ApprovalService approvalService,
            AuditService auditService
    ) {
        this.orderRepository = orderRepository;
        this.productionOrderRepository = productionOrderRepository;
        this.stockBatchRepository = stockBatchRepository;
        this.bomRepository = bomRepository;
        this.skuRepository = skuRepository;
        this.warehouseRepository = warehouseRepository;
        this.inventoryService = inventoryService;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.approvalService = approvalService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<PackingDtos.PackingOrderDto> list(String status, Pageable pageable) {
        Specification<PackingOrder> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (status != null && !status.isBlank()) {
            spec = spec.and((r, _, cb) -> cb.equal(r.get("status"), status.trim().toUpperCase()));
        }
        return PageResponse.from(orderRepository.findAll(spec, pageable).map(PackingService::toDto));
    }

    @Transactional(readOnly = true)
    public PackingDtos.PackingOrderDto get(UUID id) {
        return toDto(findOrThrow(id));
    }

    @Transactional
    public PackingDtos.PackingOrderDto create(PackingDtos.CreatePackingOrderRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Sku bulkSku = skuRepository.findById(request.bulkSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Bulk SKU not found"));
        Warehouse bulkWh = warehouseRepository.findById(request.bulkWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Bulk warehouse not found"));
        Sku targetSku = skuRepository.findById(request.targetSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Target packed SKU not found"));
        Warehouse targetWh = warehouseRepository.findById(request.targetWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Target FG warehouse not found"));

        if (targetSku.getPackWeightKg() == null || targetSku.getPackWeightKg().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Target SKU must have positive packWeightKg");
        }
        if (targetSku.getProduct().getItemType() != ItemType.FINISHED_GOOD) {
            throw new DomainException.BusinessRuleViolationException("Target SKU must belong to a FINISHED_GOOD product");
        }

        ProductionOrder prodOrder = request.productionOrderId() != null
                ? productionOrderRepository.findById(request.productionOrderId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Source production order not found"))
                : null;
        StockBatch srcBatch = request.sourceBatchId() != null
                ? stockBatchRepository.findById(request.sourceBatchId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Source bulk batch not found"))
                : null;
        Bom bom = request.bomId() != null
                ? bomRepository.findById(request.bomId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("BOM not found"))
                : null;

        PackingOrder order = new PackingOrder();
        order.setPackingNo("PKG-" + request.packingDate().getYear() + "-"
                + String.format("%05d", orderRepository.countByTenantId(tenantId) + 1));
        order.setPackingDate(request.packingDate());
        order.setProductionOrder(prodOrder);
        order.setSourceBatch(srcBatch);
        order.setBom(bom);
        order.setBulkSku(bulkSku);
        order.setBulkWarehouse(bulkWh);
        order.setTargetSku(targetSku);
        order.setTargetWarehouse(targetWh);
        order.setLineName(request.lineName());
        order.setPackWeightKg(targetSku.getPackWeightKg());
        order.setPlannedBulkKg(request.plannedBulkKg());
        order.setMrp(request.mrp() != null ? request.mrp() : targetSku.getMrp());
        order.setStatus("OPEN");
        order.setRemarks(request.remarks());

        PackingOrder saved = orderRepository.saveAndFlush(order);
        PackingDtos.PackingOrderDto dto = toDto(saved);
        auditService.record("PackingOrder", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Planned packing order " + saved.getPackingNo());
        return dto;
    }

    @Transactional
    public PackingDtos.PackingOrderDto issueMaterials(UUID orderId, PackingDtos.IssueToPackingRequest request) {
        PackingOrder order = findOrThrow(orderId);
        if ("RECONCILED".equals(order.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("Packing order is already reconciled and immutable");
        }

        BigDecimal bulkQty = ScaleConstants.weight(request.bulkQtyKg());
        List<InventoryDtos.ConsumedBatchSlice> bulkSlices;
        UUID specificBatchId = request.specificBulkBatchId() != null
                ? request.specificBulkBatchId()
                : (order.getSourceBatch() != null ? order.getSourceBatch().getId() : null);

        if (specificBatchId != null) {
            InventoryDtos.ConsumedBatchSlice slice = inventoryService.consumeSpecificBatch(
                    specificBatchId,
                    bulkQty,
                    request.issueDate(),
                    StockTxType.PACKAGING_ISSUE,
                    "PackingOrder",
                    order.getId(),
                    "Issued bulk to packing order " + order.getPackingNo()
            );
            bulkSlices = List.of(slice);
            if (order.getSourceBatch() == null) {
                order.setSourceBatch(slice.batch());
            }
        } else {
            bulkSlices = inventoryService.consumeFifo(
                    order.getBulkSku().getId(),
                    order.getBulkWarehouse().getId(),
                    bulkQty,
                    request.issueDate(),
                    StockTxType.PACKAGING_ISSUE,
                    "PackingOrder",
                    order.getId(),
                    "Issued bulk to packing order " + order.getPackingNo(),
                    true
            );
            if (order.getSourceBatch() == null && !bulkSlices.isEmpty()) {
                order.setSourceBatch(bulkSlices.getFirst().batch());
            }
        }

        BigDecimal addedBulkCost = bulkSlices.stream()
                .map(InventoryDtos.ConsumedBatchSlice::totalCost)
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);

        order.setBulkIssuedKg(order.getBulkIssuedKg().add(bulkQty));
        order.setBulkCost(order.getBulkCost().add(addedBulkCost));
        order.setExpectedPackCount(
                order.getBulkIssuedKg().divide(order.getPackWeightKg(), 0, java.math.RoundingMode.FLOOR).intValueExact());

        BigDecimal addedPkgCost = ScaleConstants.money(BigDecimal.ZERO);
        if (request.packagingMaterials() != null) {
            for (PackingDtos.PackagingConsumableIssueRequest pkgReq : request.packagingMaterials()) {
                Sku pkgSku = skuRepository.findById(pkgReq.packagingSkuId())
                        .orElseThrow(() -> new DomainException.ResourceNotFoundException("Packaging SKU not found"));
                Warehouse pkgWh = warehouseRepository.findById(pkgReq.warehouseId())
                        .orElseThrow(() -> new DomainException.ResourceNotFoundException("Packaging warehouse not found"));

                List<InventoryDtos.ConsumedBatchSlice> pkgSlices = inventoryService.consumeFifo(
                        pkgSku.getId(),
                        pkgWh.getId(),
                        pkgReq.quantity(),
                        request.issueDate(),
                        StockTxType.PACKAGING_ISSUE,
                        "PackingOrder",
                        order.getId(),
                        "Issued packaging material to " + order.getPackingNo(),
                        false
                );
                for (InventoryDtos.ConsumedBatchSlice slice : pkgSlices) {
                    PackingMaterialIssue line = new PackingMaterialIssue();
                    line.setTenantId(order.getTenantId());
                    line.setPackingOrder(order);
                    line.setPackagingSku(pkgSku);
                    line.setWarehouse(pkgWh);
                    line.setSourceBatch(slice.batch());
                    line.setIssuedQty(slice.quantityConsumed());
                    line.setUnitCost(slice.unitCost());
                    line.setTotalCost(slice.totalCost());
                    order.getMaterialIssues().add(line);
                    addedPkgCost = addedPkgCost.add(slice.totalCost());
                }
            }
        }

        order.setPackagingMaterialCost(order.getPackagingMaterialCost().add(addedPkgCost));
        order.setStatus("ISSUED");
        PackingOrder saved = orderRepository.saveAndFlush(order);
        PackingDtos.PackingOrderDto dto = toDto(saved);
        auditService.record("PackingOrder", saved.getId().toString(), AuditAction.UPDATE, null, dto,
                "Issued " + bulkQty + " kg bulk to " + saved.getPackingNo());
        return dto;
    }

    @Transactional
    public PackingDtos.PackingOrderDto reconcile(UUID orderId, PackingDtos.ReconcilePackingRequest request) {
        PackingOrder order = findOrThrow(orderId);
        if (!"ISSUED".equals(order.getStatus()) || order.getBulkIssuedKg().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Materials must be issued before reconciling packing order");
        }

        PackingReconciler.ReconciliationResult res = PackingReconciler.reconcileBulk(
                order.getBulkIssuedKg(),
                order.getPackWeightKg(),
                request.actualPackCount(),
                request.remainingBulkKg()
        );

        BigDecimal returnedBulkCost = ScaleConstants.money(BigDecimal.ZERO);
        if (res.remainingBulkKg().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal bulkUnitCost = ScaleConstants.money(
                    order.getBulkCost().divide(order.getBulkIssuedKg(), ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE));
            returnedBulkCost = ScaleConstants.money(res.remainingBulkKg().multiply(bulkUnitCost));
            inventoryService.receiveBatch(
                    order.getPackingNo() + "-REM",
                    order.getBulkSku(),
                    order.getBulkWarehouse(),
                    null,
                    "PackingReturn",
                    order.getId(),
                    request.reconcileDate(),
                    order.getSourceBatch() != null ? order.getSourceBatch().getMfgDate() : request.reconcileDate(),
                    order.getSourceBatch() != null ? order.getSourceBatch().getExpiryDate() : null,
                    res.remainingBulkKg(),
                    0,
                    bulkUnitCost,
                    null,
                    QualityStatus.RELEASED,
                    StockTxType.PACKAGING_OUTPUT,
                    "Unused bulk returned from " + order.getPackingNo()
            );
        }

        BigDecimal netPkgCost = reconcilePackagingLines(order, request.reconcileDate(), request.packagingReconciliation());
        BigDecimal netBulkCost = ScaleConstants.money(order.getBulkCost().subtract(returnedBulkCost).max(BigDecimal.ZERO));
        BigDecimal labourCost = ScaleConstants.money(request.labourOverheadCost() != null ? request.labourOverheadCost() : BigDecimal.ZERO);
        BigDecimal totalPackedCost = ScaleConstants.money(netBulkCost.add(netPkgCost).add(labourCost));

        BigDecimal costPerPack = res.actualPackCount() > 0
                ? ScaleConstants.money(totalPackedCost.divide(BigDecimal.valueOf(res.actualPackCount()), ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE))
                : ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal fgUnitCostPerKg = res.packedEquivalentKg().compareTo(BigDecimal.ZERO) > 0
                ? ScaleConstants.money(totalPackedCost.divide(res.packedEquivalentKg(), ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE))
                : ScaleConstants.money(BigDecimal.ZERO);

        QualityStatus batchQuality = InventoryService.parseQualityStatus(request.qualityStatus());
        LocalDate mfgDate = request.mfgDate() != null ? request.mfgDate() : request.reconcileDate();
        LocalDate expiryDate = request.expiryDate();
        if (expiryDate == null && order.getTargetSku().getShelfLifeDays() != null) {
            expiryDate = mfgDate.plusDays(order.getTargetSku().getShelfLifeDays());
        }

        StockBatch outputBatch = null;
        if (res.actualPackCount() > 0) {
            outputBatch = inventoryService.receiveBatch(
                    order.getPackingNo(),
                    order.getTargetSku(),
                    order.getTargetWarehouse(),
                    null,
                    "PackingOrder",
                    order.getId(),
                    request.reconcileDate(),
                    mfgDate,
                    expiryDate,
                    res.packedEquivalentKg(),
                    res.actualPackCount(),
                    fgUnitCostPerKg,
                    null,
                    batchQuality,
                    StockTxType.PACKAGING_OUTPUT,
                    "Packed " + res.actualPackCount() + " packs (" + res.packedEquivalentKg() + " kg) via " + order.getPackingNo()
            );
        }

        UUID journalId = postReconciliationJournal(order, request.reconcileDate(), netBulkCost, netPkgCost, labourCost, totalPackedCost, res.actualPackCount());

        order.setExpectedPackCount(res.expectedPackCount());
        order.setActualPackCount(res.actualPackCount());
        order.setPackedEquivalentKg(res.packedEquivalentKg());
        order.setRemainingBulkKg(res.remainingBulkKg());
        order.setPackingLossKg(res.packingLossKg());
        order.setLossPercent(res.lossPercent());
        order.setLossAlert(res.lossAlert());
        order.setBulkCost(netBulkCost);
        order.setPackagingMaterialCost(netPkgCost);
        order.setLabourOverheadCost(labourCost);
        order.setTotalPackedCost(totalPackedCost);
        order.setCostPerPack(costPerPack);
        order.setMfgDate(mfgDate);
        order.setExpiryDate(expiryDate);
        order.setQualityStatus(batchQuality == QualityStatus.RELEASED ? "PASSED" : batchQuality.name());
        order.setStatus("RECONCILED");
        order.setOutputBatch(outputBatch);
        order.setJournalEntryId(journalId);
        order.setVarianceReason(request.varianceReason());

        PackingOrder saved = orderRepository.saveAndFlush(order);
        if (res.lossAlert()) {
            approvalService.recordPending(
                    ApprovalType.PACKAGING_LOSS_OVERRIDE,
                    "PackingOrder",
                    saved.getId(),
                    saved.getPackingNo() + ": packing loss " + res.packingLossKg() + " kg (" + res.lossPercent() + "%) exceeds tolerance"
            );
        }

        PackingDtos.PackingOrderDto dto = toDto(saved);
        auditService.record("PackingOrder", saved.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Reconciled packing order " + saved.getPackingNo() + " (" + res.actualPackCount() + " packs)");
        return dto;
    }

    @Transactional
    public PackingDtos.PackingOrderDto releaseQuality(UUID orderId, PackingDtos.QualityReleaseRequest request) {
        PackingOrder order = findOrThrow(orderId);
        if (!"RECONCILED".equals(order.getStatus()) || order.getOutputBatch() == null) {
            throw new DomainException.BusinessRuleViolationException("Packing order must be reconciled with output batch before QC release");
        }
        QualityStatus next = InventoryService.parseQualityStatus(request.qualityStatus());
        inventoryService.updateQualityStatus(order.getOutputBatch().getId(), next, request.comments());
        order.setQualityStatus(next == QualityStatus.RELEASED ? "PASSED" : next.name());
        PackingOrder saved = orderRepository.saveAndFlush(order);
        return toDto(saved);
    }

    private BigDecimal reconcilePackagingLines(
            PackingOrder order,
            LocalDate reconcileDate,
            List<PackingDtos.PackagingConsumableReconcileRequest> lines
    ) {
        if (order.getMaterialIssues().isEmpty()) {
            return ScaleConstants.money(BigDecimal.ZERO);
        }
        if (lines == null || lines.isEmpty()) {
            throw new DomainException.BusinessRuleViolationException(
                    "Packaging material reconciliation (used/returned/damaged) is required for issued consumables");
        }
        Map<UUID, PackingDtos.PackagingConsumableReconcileRequest> byId = lines.stream()
                .collect(Collectors.toMap(PackingDtos.PackagingConsumableReconcileRequest::issueLineId, Function.identity()));

        BigDecimal netCost = ScaleConstants.money(BigDecimal.ZERO);
        for (PackingMaterialIssue issue : order.getMaterialIssues()) {
            PackingDtos.PackagingConsumableReconcileRequest rec = byId.get(issue.getId());
            if (rec == null) {
                throw new DomainException.BusinessRuleViolationException(
                        "Missing reconciliation quantities for packaging SKU " + issue.getPackagingSku().getCode());
            }
            PackingReconciler.MaterialBalance bal = PackingReconciler.validatePackagingBalance(
                    issue.getIssuedQty(), rec.usedQty(), rec.returnedQty(), rec.damagedQty());

            issue.setUsedQty(bal.usedQty());
            issue.setReturnedQty(bal.returnedQty());
            issue.setDamagedQty(bal.damagedQty());

            BigDecimal returnedCost = ScaleConstants.money(bal.returnedQty().multiply(issue.getUnitCost()));
            if (bal.returnedQty().compareTo(BigDecimal.ZERO) > 0) {
                inventoryService.receiveBatch(
                        order.getPackingNo() + "-PKGRET",
                        issue.getPackagingSku(),
                        issue.getWarehouse(),
                        null,
                        "PackingReturn",
                        order.getId(),
                        reconcileDate,
                        reconcileDate,
                        null,
                        bal.returnedQty(),
                        0,
                        issue.getUnitCost(),
                        null,
                        QualityStatus.RELEASED,
                        StockTxType.PACKAGING_OUTPUT,
                        "Unused packaging returned from " + order.getPackingNo()
                );
            }
            BigDecimal lineNet = ScaleConstants.money(issue.getTotalCost().subtract(returnedCost).max(BigDecimal.ZERO));
            issue.setTotalCost(lineNet);
            netCost = netCost.add(lineNet);
        }
        return ScaleConstants.money(netCost);
    }

    private UUID postReconciliationJournal(
            PackingOrder order, LocalDate date,
            BigDecimal netBulkCost, BigDecimal netPkgCost, BigDecimal labourCost, BigDecimal totalCost, int actualPacks
    ) {
        if (totalCost.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        var packedFgAcc = accountingSeedService.requireSystemAccount(
                actualPacks > 0 ? SystemAccountRole.PACKED_FG_INVENTORY : SystemAccountRole.INVENTORY_ADJUSTMENT);
        var bulkFgAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.BULK_FG_INVENTORY);
        var pkgAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.PACKAGING_INVENTORY);
        var directCostAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.DIRECT_COST);

        List<AccountingDtos.JournalLineCommand> lines = new ArrayList<>();
        lines.add(new AccountingDtos.JournalLineCommand(packedFgAcc.getId(), null, null,
                totalCost, BigDecimal.ZERO, "Packed FG received " + order.getPackingNo()));
        if (netBulkCost.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new AccountingDtos.JournalLineCommand(bulkFgAcc.getId(), null, null,
                    BigDecimal.ZERO, netBulkCost, "Bulk flour/besan consumed " + order.getPackingNo()));
        }
        if (netPkgCost.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new AccountingDtos.JournalLineCommand(pkgAcc.getId(), null, null,
                    BigDecimal.ZERO, netPkgCost, "Packaging consumables consumed " + order.getPackingNo()));
        }
        if (labourCost.compareTo(BigDecimal.ZERO) > 0) {
            lines.add(new AccountingDtos.JournalLineCommand(directCostAcc.getId(), null, null,
                    BigDecimal.ZERO, labourCost, "Packing labour & overhead " + order.getPackingNo()));
        }
        JournalEntry je = accountingService.postJournal(
                date, "PACKING_RECONCILE", order.getId(),
                "Packing order " + order.getPackingNo() + " (" + actualPacks + " packs)", lines);
        return je.getId();
    }

    private PackingOrder findOrThrow(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Packing order not found"));
    }

    public static PackingDtos.PackingOrderDto toDto(PackingOrder o) {
        var issues = o.getMaterialIssues().stream()
                .map(m -> new PackingDtos.MaterialIssueDto(
                        m.getId(),
                        m.getPackagingSku().getId(),
                        m.getPackagingSku().getCode(),
                        m.getPackagingSku().getName(),
                        m.getWarehouse().getId(),
                        m.getWarehouse().getCode(),
                        m.getIssuedQty(),
                        m.getUsedQty(),
                        m.getReturnedQty(),
                        m.getDamagedQty(),
                        m.getUnitCost(),
                        m.getTotalCost()
                ))
                .toList();
        return new PackingDtos.PackingOrderDto(
                o.getId(),
                o.getPackingNo(),
                o.getPackingDate(),
                o.getProductionOrder() != null ? o.getProductionOrder().getId() : null,
                o.getProductionOrder() != null ? o.getProductionOrder().getBatchNumber() : null,
                o.getSourceBatch() != null ? o.getSourceBatch().getId() : null,
                o.getSourceBatch() != null ? o.getSourceBatch().getBatchNumber() : null,
                o.getBulkSku().getId(),
                o.getBulkSku().getCode(),
                o.getBulkWarehouse().getCode(),
                o.getTargetSku().getId(),
                o.getTargetSku().getCode(),
                o.getTargetSku().getName(),
                o.getTargetWarehouse().getCode(),
                o.getLineName(),
                o.getPackWeightKg(),
                o.getPlannedBulkKg(),
                o.getBulkIssuedKg(),
                o.getExpectedPackCount(),
                o.getActualPackCount(),
                o.getPackedEquivalentKg(),
                o.getRemainingBulkKg(),
                o.getPackingLossKg(),
                o.getLossPercent(),
                o.isLossAlert(),
                o.getBulkCost(),
                o.getPackagingMaterialCost(),
                o.getLabourOverheadCost(),
                o.getTotalPackedCost(),
                o.getCostPerPack(),
                o.getMfgDate(),
                o.getExpiryDate(),
                o.getMrp(),
                o.getQualityStatus(),
                o.getStatus(),
                o.getOutputBatch() != null ? o.getOutputBatch().getId() : null,
                o.getOutputBatch() != null ? o.getOutputBatch().getBatchNumber() : null,
                o.getVarianceReason(),
                o.getRemarks(),
                issues
        );
    }
}
