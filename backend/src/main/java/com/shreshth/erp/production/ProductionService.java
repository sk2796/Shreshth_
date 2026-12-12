package com.shreshth.erp.production;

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
import com.shreshth.erp.inventory.InventoryDtos;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.QualityStatus;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantContext;
import com.shreshth.erp.tenant.TenantRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ProductionService {

    private final ProductionOrderRepository orderRepository;
    private final ProductionAdjustmentRepository adjustmentRepository;
    private final ProductionQualityCheckRepository qcRepository;
    private final BomRepository bomRepository;
    private final SkuRepository skuRepository;
    private final WarehouseRepository warehouseRepository;
    private final TenantRepository tenantRepository;
    private final InventoryService inventoryService;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final ApprovalService approvalService;
    private final AuditService auditService;

    public ProductionService(
            ProductionOrderRepository orderRepository,
            ProductionAdjustmentRepository adjustmentRepository,
            ProductionQualityCheckRepository qcRepository,
            BomRepository bomRepository,
            SkuRepository skuRepository,
            WarehouseRepository warehouseRepository,
            TenantRepository tenantRepository,
            InventoryService inventoryService,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            ApprovalService approvalService,
            AuditService auditService
    ) {
        this.orderRepository = orderRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.qcRepository = qcRepository;
        this.bomRepository = bomRepository;
        this.skuRepository = skuRepository;
        this.warehouseRepository = warehouseRepository;
        this.tenantRepository = tenantRepository;
        this.inventoryService = inventoryService;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.approvalService = approvalService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductionDtos.ProductionOrderDto> list(String status, Boolean yieldAlert, Pageable pageable) {
        Specification<ProductionOrder> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (status != null && !status.isBlank()) {
            spec = spec.and((r, _, cb) -> cb.equal(r.get("status"), status.trim().toUpperCase()));
        }
        if (yieldAlert != null) {
            spec = spec.and((r, _, cb) -> cb.equal(r.get("yieldAlert"), yieldAlert));
        }
        return PageResponse.from(orderRepository.findAll(spec, pageable).map(this::toDto));
    }

    @Transactional(readOnly = true)
    public ProductionDtos.ProductionOrderDto get(UUID id) {
        return toDto(findOrThrow(id));
    }

    @Transactional
    public ProductionDtos.ProductionOrderDto createOrder(ProductionDtos.CreateProductionOrderRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String batchNo = (request.batchNumber() != null && !request.batchNumber().isBlank())
                ? request.batchNumber().trim().toUpperCase()
                : "MILL-" + request.productionDate().getYear() + "-"
                + String.format("%05d", orderRepository.countByTenantId(tenantId) + 1);

        if (orderRepository.existsByTenantIdAndBatchNumberIgnoreCase(tenantId, batchNo)) {
            throw new DomainException.DuplicateResourceException("Batch number already exists: " + batchNo);
        }

        Bom bom = request.bomId() != null
                ? bomRepository.findById(request.bomId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("BOM not found"))
                : null;
        Sku inputSku = skuRepository.findById(request.inputSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Input SKU not found"));
        Sku outputSku = skuRepository.findById(request.outputSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Output SKU not found"));
        Sku byproductSku = request.byproductSkuId() != null
                ? skuRepository.findById(request.byproductSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Byproduct SKU not found"))
                : null;
        Warehouse srcWh = warehouseRepository.findById(request.sourceWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Source warehouse not found"));
        Warehouse outWh = warehouseRepository.findById(request.outputWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Output warehouse not found"));
        Warehouse bpWh = request.byproductWarehouseId() != null
                ? warehouseRepository.findById(request.byproductWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Byproduct warehouse not found"))
                : null;

        ProductionOrder order = new ProductionOrder();
        order.setBatchNumber(batchNo);
        order.setProductionDate(request.productionDate());
        order.setBom(bom);
        order.setInputSku(inputSku);
        order.setOutputSku(outputSku);
        order.setByproductSku(byproductSku);
        order.setSourceWarehouse(srcWh);
        order.setOutputWarehouse(outWh);
        order.setByproductWarehouse(bpWh);
        order.setMachineLine(request.machineLine());
        order.setSupervisorName(request.supervisorName());
        order.setPlannedInputKg(request.plannedInputKg());
        order.setRemarks(request.remarks());
        order.setStatus("PLANNED");

        ProductionOrder saved = orderRepository.save(order);
        ProductionDtos.ProductionOrderDto dto = toDto(saved);
        auditService.record("ProductionOrder", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Planned milling batch " + batchNo);
        return dto;
    }

    @Transactional
    public ProductionDtos.ProductionOrderDto issueMaterials(UUID orderId, ProductionDtos.IssueMaterialRequest request) {
        ProductionOrder order = findOrThrow(orderId);
        assertMutable(order);

        BigDecimal qty = ScaleConstants.weight(request.inputQtyKg());
        List<InventoryDtos.ConsumedBatchSlice> slices = inventoryService.consumeFifo(
                order.getInputSku().getId(),
                order.getSourceWarehouse().getId(),
                qty,
                request.issueDate(),
                StockTxType.PRODUCTION_ISSUE,
                "ProductionOrder",
                order.getId(),
                "Issued to milling batch " + order.getBatchNumber(),
                false
        );

        BigDecimal addedCost = ScaleConstants.money(BigDecimal.ZERO);
        for (InventoryDtos.ConsumedBatchSlice slice : slices) {
            ProductionMaterialIssue issue = new ProductionMaterialIssue();
            issue.setTenantId(order.getTenantId());
            issue.setProductionOrder(order);
            issue.setSku(order.getInputSku());
            issue.setBatch(slice.batch());
            issue.setIssuedQty(slice.quantityConsumed());
            issue.setUnitCost(slice.unitCost());
            issue.setLineCost(slice.totalCost());
            order.getMaterialIssues().add(issue);
            addedCost = addedCost.add(slice.totalCost());
        }

        order.setActualInputKg(order.getActualInputKg().add(qty));
        order.setRawMaterialCost(order.getRawMaterialCost().add(addedCost));
        order.setStatus("ISSUED");

        if (addedCost.compareTo(BigDecimal.ZERO) > 0) {
            var wipAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.WIP_INVENTORY);
            var rawAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.RAW_MATERIAL_INVENTORY);
            JournalEntry je = accountingService.postJournal(
                    request.issueDate(),
                    "PRODUCTION_ISSUE",
                    order.getId(),
                    "WIP Material Issue for " + order.getBatchNumber(),
                    List.of(
                            new AccountingDtos.JournalLineCommand(wipAcc.getId(), null, null,
                                    addedCost, BigDecimal.ZERO, "Issued " + qty + " kg to " + order.getBatchNumber()),
                            new AccountingDtos.JournalLineCommand(rawAcc.getId(), null, null,
                                    BigDecimal.ZERO, addedCost, "Raw material consumed " + order.getBatchNumber())
                    )
            );
            order.setIssueJournalId(je.getId());
        }

        ProductionOrder saved = orderRepository.save(order);
        ProductionDtos.ProductionOrderDto dto = toDto(saved);
        auditService.record("ProductionOrder", saved.getId().toString(), AuditAction.UPDATE, null, dto,
                "Issued " + qty + " kg to batch " + saved.getBatchNumber());
        return dto;
    }

    @Transactional
    public ProductionDtos.ProductionOrderDto recordQualityCheck(UUID orderId, ProductionDtos.QualityCheckRequest request) {
        ProductionOrder order = findOrThrow(orderId);
        assertMutable(order);

        String result = request.result().trim().toUpperCase();
        if (!List.of("PASSED", "HOLD", "REJECTED").contains(result)) {
            throw new DomainException.BusinessRuleViolationException("QC result must be PASSED, HOLD, or REJECTED");
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        ProductionQualityCheck qc = new ProductionQualityCheck();
        qc.setTenantId(order.getTenantId());
        qc.setProductionOrder(order);
        qc.setCheckedAt(Instant.now());
        qc.setCheckedBy(auth != null ? auth.getName() : "system");
        qc.setMoisturePercent(request.moisturePercent());
        qc.setGranulationNotes(request.granulationNotes());
        qc.setSensoryOk(request.sensoryOk());
        qc.setResult(result);
        qc.setRemarks(request.remarks());
        qcRepository.save(qc);

        order.setQualityStatus(result);
        ProductionOrder saved = orderRepository.save(order);
        return toDto(saved);
    }

    @Transactional
    public ProductionDtos.ProductionOrderDto closeBatch(UUID orderId, ProductionDtos.CloseBatchRequest request) {
        ProductionOrder order = findOrThrow(orderId);
        assertMutable(order);
        if (!"ISSUED".equals(order.getStatus()) || order.getActualInputKg().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "Materials must be issued before closing batch " + order.getBatchNumber());
        }

        Tenant tenant = tenantRepository.findById(order.getTenantId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));

        // Core rule: wastage_kg and yield_percent are strictly computed by the system
        MassBalanceCalculator.Result mb = MassBalanceCalculator.calculate(
                order.getActualInputKg(),
                request.flourOutputKg(),
                request.byproductKg(),
                tenant.getExpectedYieldMin(),
                tenant.getExpectedYieldMax()
        );

        BigDecimal labour = ScaleConstants.money(request.directLabourCost());
        BigDecimal overhead = ScaleConstants.money(request.overheadCost());
        BigDecimal totalWip = ScaleConstants.money(order.getRawMaterialCost().add(labour).add(overhead));
        BigDecimal unitCost = mb.flourKg().compareTo(BigDecimal.ZERO) > 0
                ? totalWip.divide(mb.flourKg(), ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE)
                : ScaleConstants.money(BigDecimal.ZERO);

        order.setFlourOutputKg(mb.flourKg());
        order.setByproductKg(mb.byproductKg());
        order.setWastageKg(mb.wastageKg());
        order.setYieldPercent(mb.yieldPercent());
        order.setYieldAlert(mb.yieldAlert());
        order.setDirectLabourCost(labour);
        order.setOverheadCost(overhead);
        order.setTotalWipCost(totalWip);
        order.setOutputUnitCost(unitCost);
        if ("PENDING".equals(order.getQualityStatus())) {
            order.setQualityStatus("PASSED");
        }
        order.setStatus("CLOSED");
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        order.setClosedAt(Instant.now());
        order.setClosedBy(auth != null ? auth.getName() : "system");
        if (request.remarks() != null) {
            order.setRemarks(request.remarks());
        }

        QualityStatus batchQuality = switch (order.getQualityStatus()) {
            case "HOLD" -> QualityStatus.HOLD;
            case "REJECTED" -> QualityStatus.REJECTED;
            default -> QualityStatus.RELEASED;
        };

        if (mb.flourKg().compareTo(BigDecimal.ZERO) > 0) {
            inventoryService.receiveBatch(
                    order.getBatchNumber(),
                    order.getOutputSku(),
                    order.getOutputWarehouse(),
                    null,
                    "ProductionOrder",
                    order.getId(),
                    order.getProductionDate(),
                    order.getProductionDate(),
                    request.expiryDate(),
                    mb.flourKg(),
                    0,
                    unitCost,
                    null,
                    batchQuality,
                    StockTxType.PRODUCTION_OUTPUT,
                    "Bulk output from batch " + order.getBatchNumber()
            );
        }

        if (mb.byproductKg().compareTo(BigDecimal.ZERO) > 0 && order.getByproductSku() != null) {
            Warehouse bpWh = order.getByproductWarehouse() != null
                    ? order.getByproductWarehouse() : order.getOutputWarehouse();
            inventoryService.receiveBatch(
                    order.getBatchNumber() + "-BRAN",
                    order.getByproductSku(),
                    bpWh,
                    null,
                    "ProductionOrder",
                    order.getId(),
                    order.getProductionDate(),
                    order.getProductionDate(),
                    null,
                    mb.byproductKg(),
                    0,
                    ScaleConstants.money(BigDecimal.ZERO),
                    null,
                    QualityStatus.RELEASED,
                    StockTxType.PRODUCTION_OUTPUT,
                    "By-product from batch " + order.getBatchNumber()
            );
        }

        if (totalWip.compareTo(BigDecimal.ZERO) > 0) {
            var bulkFgAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.BULK_FG_INVENTORY);
            var wipAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.WIP_INVENTORY);
            var directCostAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.DIRECT_COST);

            List<AccountingDtos.JournalLineCommand> lines = new ArrayList<>();
            lines.add(new AccountingDtos.JournalLineCommand(bulkFgAcc.getId(), null, null,
                    totalWip, BigDecimal.ZERO, "Bulk FG produced " + order.getBatchNumber()));
            if (order.getRawMaterialCost().compareTo(BigDecimal.ZERO) > 0) {
                lines.add(new AccountingDtos.JournalLineCommand(wipAcc.getId(), null, null,
                        BigDecimal.ZERO, order.getRawMaterialCost(), "WIP cleared " + order.getBatchNumber()));
            }
            BigDecimal conversionCost = labour.add(overhead);
            if (conversionCost.compareTo(BigDecimal.ZERO) > 0) {
                lines.add(new AccountingDtos.JournalLineCommand(directCostAcc.getId(), null, null,
                        BigDecimal.ZERO, conversionCost, "Labour & overhead absorbed " + order.getBatchNumber()));
            }
            JournalEntry je = accountingService.postJournal(
                    order.getProductionDate(), "PRODUCTION_CLOSE", order.getId(),
                    "Production completion " + order.getBatchNumber(), lines);
            order.setCloseJournalId(je.getId());
        }

        ProductionOrder saved = orderRepository.save(order);
        if (mb.yieldAlert()) {
            approvalService.recordPending(
                    ApprovalType.PRODUCTION_LOSS_OVERRIDE,
                    "ProductionOrder",
                    saved.getId(),
                    "Batch " + saved.getBatchNumber() + " yield " + mb.yieldPercent()
                            + "% outside expected range [" + tenant.getExpectedYieldMin()
                            + "% - " + tenant.getExpectedYieldMax() + "%]"
            );
        }

        ProductionDtos.ProductionOrderDto dto = toDto(saved);
        auditService.record("ProductionOrder", saved.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Closed batch " + saved.getBatchNumber() + " (yield=" + mb.yieldPercent() + "%, wastage=" + mb.wastageKg() + " kg)");
        return dto;
    }

    @Transactional
    public ProductionDtos.ProductionOrderDto adjustClosedBatch(
            UUID orderId,
            ProductionDtos.ProductionAdjustmentRequest request
    ) {
        ProductionOrder order = findOrThrow(orderId);
        if (!"CLOSED".equals(order.getStatus())) {
            throw new DomainException.BusinessRuleViolationException(
                    "Adjustments can only be posted against CLOSED batches");
        }
        BigDecimal flourDelta = ScaleConstants.weight(request.flourDeltaKg());
        BigDecimal bpDelta = ScaleConstants.weight(request.byproductDeltaKg());
        if (flourDelta.compareTo(BigDecimal.ZERO) == 0 && bpDelta.compareTo(BigDecimal.ZERO) == 0) {
            throw new DomainException.BusinessRuleViolationException("Adjustment deltas cannot both be zero");
        }

        var existingAdjs = adjustmentRepository.findByProductionOrderIdOrderByAdjustmentDateAscCreatedAtAsc(orderId);
        BigDecimal effFlour = order.getFlourOutputKg().add(
                existingAdjs.stream().map(ProductionAdjustment::getFlourDeltaKg).reduce(BigDecimal.ZERO, BigDecimal::add))
                .add(flourDelta);
        BigDecimal effBp = order.getByproductKg().add(
                existingAdjs.stream().map(ProductionAdjustment::getByproductDeltaKg).reduce(BigDecimal.ZERO, BigDecimal::add))
                .add(bpDelta);

        Tenant tenant = tenantRepository.findById(order.getTenantId()).orElseThrow();
        // Validate adjusted mass balance still holds!
        MassBalanceCalculator.calculate(order.getActualInputKg(), effFlour, effBp,
                tenant.getExpectedYieldMin(), tenant.getExpectedYieldMax());

        if (flourDelta.compareTo(BigDecimal.ZERO) > 0) {
            inventoryService.receiveBatch(
                    order.getBatchNumber() + "-ADJ",
                    order.getOutputSku(),
                    order.getOutputWarehouse(),
                    null,
                    "ProductionAdjustment",
                    order.getId(),
                    request.adjustmentDate(),
                    order.getProductionDate(),
                    null,
                    flourDelta,
                    0,
                    order.getOutputUnitCost(),
                    null,
                    QualityStatus.RELEASED,
                    StockTxType.ADJUSTMENT,
                    "Adjustment to closed batch " + order.getBatchNumber() + ": " + request.reason()
            );
        } else if (flourDelta.compareTo(BigDecimal.ZERO) < 0) {
            inventoryService.consumeFifo(
                    order.getOutputSku().getId(),
                    order.getOutputWarehouse().getId(),
                    flourDelta.abs(),
                    request.adjustmentDate(),
                    StockTxType.ADJUSTMENT,
                    "ProductionAdjustment",
                    order.getId(),
                    "Negative adjustment to closed batch " + order.getBatchNumber() + ": " + request.reason(),
                    false
            );
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        ProductionAdjustment adj = new ProductionAdjustment();
        adj.setTenantId(order.getTenantId());
        adj.setAdjustmentNo("PADJ-" + request.adjustmentDate().getYear() + "-"
                + String.format("%05d", adjustmentRepository.countByTenantId(order.getTenantId()) + 1));
        adj.setProductionOrder(order);
        adj.setAdjustmentDate(request.adjustmentDate());
        adj.setFlourDeltaKg(flourDelta);
        adj.setByproductDeltaKg(bpDelta);
        adj.setReason(request.reason().trim());
        adj.setApprovedBy(auth != null ? auth.getName() : "system");
        ProductionAdjustment savedAdj = adjustmentRepository.save(adj);
        var adjDto = new ProductionDtos.AdjustmentDto(
                savedAdj.getId(), savedAdj.getAdjustmentNo(), savedAdj.getAdjustmentDate(),
                savedAdj.getFlourDeltaKg(), savedAdj.getByproductDeltaKg(), savedAdj.getReason(), savedAdj.getApprovedBy());

        auditService.record("ProductionAdjustment", savedAdj.getId().toString(), AuditAction.CREATE, null, adjDto,
                "Posted adjustment " + savedAdj.getAdjustmentNo() + " on closed batch " + order.getBatchNumber());
        return toDto(order);
    }

    private static void assertMutable(ProductionOrder order) {
        if ("CLOSED".equals(order.getStatus())) {
            throw new DomainException.BusinessRuleViolationException(
                    "Closed production batch " + order.getBatchNumber() + " is immutable; post an adjustment entry instead");
        }
    }

    private ProductionOrder findOrThrow(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Production order not found"));
    }

    private ProductionDtos.ProductionOrderDto toDto(ProductionOrder o) {
        var issues = o.getMaterialIssues().stream()
                .map(i -> new ProductionDtos.MaterialIssueDto(
                        i.getId(), i.getSku().getId(), i.getSku().getCode(),
                        i.getBatch().getId(), i.getBatch().getBatchNumber(),
                        i.getIssuedQty(), i.getUnitCost(), i.getLineCost()))
                .toList();

        var adjs = adjustmentRepository.findByProductionOrderIdOrderByAdjustmentDateAscCreatedAtAsc(o.getId()).stream()
                .map(a -> new ProductionDtos.AdjustmentDto(
                        a.getId(), a.getAdjustmentNo(), a.getAdjustmentDate(),
                        a.getFlourDeltaKg(), a.getByproductDeltaKg(), a.getReason(), a.getApprovedBy()))
                .toList();

        var qcs = qcRepository.findByProductionOrderIdOrderByCheckedAtDesc(o.getId()).stream()
                .map(q -> new ProductionDtos.QualityCheckDto(
                        q.getId(), q.getCheckedAt(), q.getCheckedBy(), q.getMoisturePercent(),
                        q.getGranulationNotes(), q.isSensoryOk(), q.getResult(), q.getRemarks()))
                .toList();

        BigDecimal effFlour = o.getFlourOutputKg().add(
                adjs.stream().map(ProductionDtos.AdjustmentDto::flourDeltaKg).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal effBp = o.getByproductKg().add(
                adjs.stream().map(ProductionDtos.AdjustmentDto::byproductDeltaKg).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal effWastage = ScaleConstants.weight(o.getActualInputKg().subtract(effFlour.add(effBp)));
        BigDecimal effYield = o.getActualInputKg().compareTo(BigDecimal.ZERO) > 0
                ? effFlour.multiply(new BigDecimal("100"))
                        .divide(o.getActualInputKg(), ScaleConstants.PERCENT_SCALE, ScaleConstants.ROUNDING_MODE)
                : ScaleConstants.percent(BigDecimal.ZERO);

        return new ProductionDtos.ProductionOrderDto(
                o.getId(), o.getBatchNumber(), o.getProductionDate(),
                o.getBom() != null ? o.getBom().getId() : null,
                o.getBom() != null ? o.getBom().getCode() : null,
                o.getInputSku().getId(), o.getInputSku().getCode(), o.getInputSku().getName(),
                o.getOutputSku().getId(), o.getOutputSku().getCode(), o.getOutputSku().getName(),
                o.getByproductSku() != null ? o.getByproductSku().getId() : null,
                o.getByproductSku() != null ? o.getByproductSku().getCode() : null,
                o.getSourceWarehouse().getId(), o.getSourceWarehouse().getCode(),
                o.getOutputWarehouse().getId(), o.getOutputWarehouse().getCode(),
                o.getByproductWarehouse() != null ? o.getByproductWarehouse().getId() : null,
                o.getMachineLine(), o.getSupervisorName(),
                o.getPlannedInputKg(), o.getActualInputKg(),
                o.getFlourOutputKg(), o.getByproductKg(), o.getWastageKg(), o.getYieldPercent(), o.isYieldAlert(),
                effFlour, effBp, effWastage, effYield,
                o.getRawMaterialCost(), o.getDirectLabourCost(), o.getOverheadCost(),
                o.getTotalWipCost(), o.getOutputUnitCost(),
                o.getQualityStatus(), o.getStatus(), o.getClosedAt(), o.getClosedBy(), o.getRemarks(),
                issues, adjs, qcs
        );
    }
}
