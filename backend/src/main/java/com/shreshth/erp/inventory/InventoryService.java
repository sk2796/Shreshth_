package com.shreshth.erp.inventory;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.accounting.AccountingSeedService;
import com.shreshth.erp.accounting.AccountingService;
import com.shreshth.erp.accounting.JournalEntry;
import com.shreshth.erp.accounting.SystemAccountRole;
import com.shreshth.erp.approvals.ApprovalService;
import com.shreshth.erp.approvals.ApprovalStatus;
import com.shreshth.erp.approvals.ApprovalType;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.ItemType;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.StorageLocation;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.masters.repository.StorageLocationRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class InventoryService {

    private final StockBatchRepository batchRepository;
    private final StockTransactionRepository txRepository;
    private final StockTransferRepository transferRepository;
    private final StockAdjustmentRepository adjustmentRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository locationRepository;
    private final com.shreshth.erp.masters.repository.SkuRepository skuRepository;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final ApprovalService approvalService;
    private final AuditService auditService;

    public InventoryService(
            StockBatchRepository batchRepository,
            StockTransactionRepository txRepository,
            StockTransferRepository transferRepository,
            StockAdjustmentRepository adjustmentRepository,
            WarehouseRepository warehouseRepository,
            StorageLocationRepository locationRepository,
            com.shreshth.erp.masters.repository.SkuRepository skuRepository,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            ApprovalService approvalService,
            AuditService auditService
    ) {
        this.batchRepository = batchRepository;
        this.txRepository = txRepository;
        this.transferRepository = transferRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.warehouseRepository = warehouseRepository;
        this.locationRepository = locationRepository;
        this.skuRepository = skuRepository;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.approvalService = approvalService;
        this.auditService = auditService;
    }

    @Transactional
    public StockBatch receiveBatchByIds(
            String batchNumber,
            UUID skuId,
            UUID warehouseId,
            UUID locationId,
            String sourceType,
            UUID sourceId,
            LocalDate receivedDate,
            LocalDate mfgDate,
            LocalDate expiryDate,
            BigDecimal quantity,
            int packCount,
            BigDecimal unitCost,
            BigDecimal moisturePercent,
            QualityStatus qualityStatus,
            StockTxType txType,
            String remarks
    ) {
        Sku sku = skuRepository.findById(skuId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found"));
        Warehouse warehouse = warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));
        StorageLocation loc = locationId != null
                ? locationRepository.findById(locationId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Storage location not found"))
                : null;
        return receiveBatch(batchNumber, sku, warehouse, loc, sourceType, sourceId, receivedDate,
                mfgDate, expiryDate, quantity, packCount, unitCost, moisturePercent, qualityStatus, txType, remarks);
    }

    @Transactional
    public StockBatch receiveBatch(
            String batchNumber,
            Sku sku,
            Warehouse warehouse,
            StorageLocation location,
            String sourceType,
            UUID sourceId,
            LocalDate receivedDate,
            LocalDate mfgDate,
            LocalDate expiryDate,
            BigDecimal quantity,
            int packCount,
            BigDecimal unitCost,
            BigDecimal moisturePercent,
            QualityStatus qualityStatus,
            StockTxType txType,
            String remarks
    ) {
        BigDecimal qty = ScaleConstants.weight(quantity);
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Batch receipt quantity must be positive");
        }
        BigDecimal cost = ScaleConstants.money(unitCost != null ? unitCost : BigDecimal.ZERO);

        StockBatch batch = new StockBatch();
        batch.setBatchNumber(batchNumber);
        batch.setSku(sku);
        batch.setWarehouse(warehouse);
        batch.setStorageLocation(location);
        batch.setItemType(sku.getProduct().getItemType());
        batch.setSourceType(sourceType);
        batch.setSourceId(sourceId);
        batch.setReceivedDate(receivedDate);
        batch.setMfgDate(mfgDate);
        batch.setExpiryDate(expiryDate);
        batch.setInitialQty(qty);
        batch.setRemainingQty(qty);
        batch.setPackCount(Math.max(0, packCount));
        batch.setRemainingPackCount(Math.max(0, packCount));
        batch.setUnitCost(cost);
        batch.setMoisturePercent(moisturePercent);
        batch.setQualityStatus(qualityStatus);
        batch.setStatus(qualityStatus == QualityStatus.REJECTED ? BatchStatus.BLOCKED : BatchStatus.AVAILABLE);

        StockBatch saved = batchRepository.save(batch);
        if (qualityStatus != QualityStatus.REJECTED) {
            appendTransaction(txType, receivedDate, sku, saved, warehouse, location,
                    qty, BigDecimal.ZERO, cost, sourceType, sourceId, remarks);
        }
        return saved;
    }

    @Transactional
    public List<InventoryDtos.ConsumedBatchSlice> consumeFifo(
            UUID skuId,
            UUID warehouseId,
            BigDecimal requiredQty,
            LocalDate txDate,
            StockTxType txType,
            String referenceType,
            UUID referenceId,
            String remarks,
            boolean preferFefo
    ) {
        BigDecimal remainingNeeded = ScaleConstants.weight(requiredQty);
        if (remainingNeeded == null || remainingNeeded.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Consumption quantity must be positive");
        }

        List<StockBatch> candidates = preferFefo
                ? batchRepository.findAvailableForFefo(skuId, warehouseId)
                : batchRepository.findAvailableForFifo(skuId, warehouseId);

        BigDecimal totalAvailable = candidates.stream()
                .map(StockBatch::getRemainingQty)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalAvailable.compareTo(remainingNeeded) < 0) {
            String skuLabel = skuRepository.findById(skuId)
                    .map(s -> s.getCode() + " (" + s.getName() + ")")
                    .orElse(skuId.toString());
            String warehouseLabel = warehouseRepository.findById(warehouseId)
                    .map(w -> w.getCode() + " (" + w.getName() + ")")
                    .orElse(warehouseId.toString());
            throw new DomainException.BusinessRuleViolationException(
                    "Insufficient released stock for SKU " + skuLabel + " in warehouse " + warehouseLabel
                            + ". Available=" + totalAvailable + ", requested=" + remainingNeeded);
        }

        List<InventoryDtos.ConsumedBatchSlice> slices = new ArrayList<>();
        for (StockBatch batch : candidates) {
            if (remainingNeeded.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }
            BigDecimal availableInBatch = batch.getRemainingQty();
            BigDecimal take = availableInBatch.min(remainingNeeded);

            deductFromBatch(batch, take);
            appendTransaction(txType, txDate, batch.getSku(), batch, batch.getWarehouse(), batch.getStorageLocation(),
                    BigDecimal.ZERO, take, batch.getUnitCost(), referenceType, referenceId, remarks);

            BigDecimal sliceCost = ScaleConstants.money(take.multiply(batch.getUnitCost()));
            slices.add(new InventoryDtos.ConsumedBatchSlice(batch, take, batch.getUnitCost(), sliceCost));
            remainingNeeded = remainingNeeded.subtract(take);
        }
        return slices;
    }

    @Transactional
    public InventoryDtos.ConsumedBatchSlice consumeSpecificBatch(
            UUID batchId,
            BigDecimal quantity,
            LocalDate txDate,
            StockTxType txType,
            String referenceType,
            UUID referenceId,
            String remarks
    ) {
        BigDecimal qty = ScaleConstants.weight(quantity);
        if (qty == null || qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Quantity must be positive");
        }
        StockBatch batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Stock batch not found"));
        if (batch.getQualityStatus() != QualityStatus.RELEASED || batch.getStatus() != BatchStatus.AVAILABLE) {
            throw new DomainException.BusinessRuleViolationException("Batch is not released/available for issue");
        }
        if (batch.getRemainingQty().compareTo(qty) < 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "Insufficient stock in batch " + batch.getBatchNumber()
                            + ". Available=" + batch.getRemainingQty() + ", requested=" + qty);
        }
        deductFromBatch(batch, qty);
        appendTransaction(txType, txDate, batch.getSku(), batch, batch.getWarehouse(), batch.getStorageLocation(),
                BigDecimal.ZERO, qty, batch.getUnitCost(), referenceType, referenceId, remarks);
        return new InventoryDtos.ConsumedBatchSlice(batch, qty, batch.getUnitCost(),
                ScaleConstants.money(qty.multiply(batch.getUnitCost())));
    }

    public static QualityStatus parseQualityStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException.BusinessRuleViolationException("Quality status is required");
        }
        return switch (raw.trim().toUpperCase()) {
            case "PASSED", "RELEASED" -> QualityStatus.RELEASED;
            case "HOLD" -> QualityStatus.HOLD;
            case "REJECTED" -> QualityStatus.REJECTED;
            default -> throw new DomainException.BusinessRuleViolationException("Invalid quality status: " + raw);
        };
    }

    @Transactional
    public StockBatch updateQualityStatus(UUID batchId, QualityStatus nextQuality, String remarks) {
        StockBatch batch = batchRepository.findById(batchId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Stock batch not found"));
        QualityStatus previous = batch.getQualityStatus();
        batch.setQualityStatus(nextQuality);
        if (nextQuality == QualityStatus.REJECTED) {
            batch.setStatus(BatchStatus.BLOCKED);
        } else if (batch.getRemainingQty().compareTo(BigDecimal.ZERO) > 0) {
            batch.setStatus(BatchStatus.AVAILABLE);
        } else {
            batch.setStatus(BatchStatus.EXHAUSTED);
        }
        StockBatch saved = batchRepository.save(batch);
        if (previous == QualityStatus.HOLD && nextQuality == QualityStatus.RELEASED) {
            appendTransaction(StockTxType.ADJUSTMENT, LocalDate.now(), saved.getSku(), saved,
                    saved.getWarehouse(), saved.getStorageLocation(), BigDecimal.ZERO, BigDecimal.ZERO,
                    saved.getUnitCost(), "StockBatch", saved.getId(),
                    remarks != null && !remarks.isBlank() ? remarks : "Quality released for sale");
        }
        auditService.record("StockBatch", saved.getId().toString(), AuditAction.STATUS_CHANGE,
                previous.name(), nextQuality.name(),
                remarks != null ? remarks : "Updated batch quality status to " + nextQuality);
        return saved;
    }

    @Transactional
    public InventoryDtos.StockTransferDto transferStock(InventoryDtos.StockTransferRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        StockBatch source = batchRepository.findById(request.sourceBatchId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Source batch not found"));
        Warehouse toWh = warehouseRepository.findById(request.toWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Destination warehouse not found"));
        if (source.getWarehouse().getId().equals(toWh.getId())) {
            throw new DomainException.BusinessRuleViolationException("Source and destination warehouse cannot be the same");
        }
        StorageLocation toLoc = request.toLocationId() != null
                ? locationRepository.findById(request.toLocationId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Destination location not found"))
                : null;

        BigDecimal qty = ScaleConstants.weight(request.quantity());
        if (source.getRemainingQty().compareTo(qty) < 0) {
            throw new DomainException.BusinessRuleViolationException("Insufficient stock in source batch for transfer");
        }

        deductFromBatch(source, qty);

        StockTransfer transfer = new StockTransfer();
        transfer.setTransferNo("TRF-" + request.transferDate().getYear() + "-"
                + String.format("%05d", transferRepository.countByTenantId(tenantId) + 1));
        transfer.setTransferDate(request.transferDate());
        transfer.setSku(source.getSku());
        transfer.setSourceBatch(source);
        transfer.setFromWarehouse(source.getWarehouse());
        transfer.setToWarehouse(toWh);
        transfer.setToLocation(toLoc);
        transfer.setQuantity(qty);
        transfer.setRemarks(request.remarks());
        StockTransfer savedTransfer = transferRepository.save(transfer);

        appendTransaction(StockTxType.TRANSFER_OUT, request.transferDate(), source.getSku(), source,
                source.getWarehouse(), source.getStorageLocation(), BigDecimal.ZERO, qty, source.getUnitCost(),
                "StockTransfer", savedTransfer.getId(), "Transfer to " + toWh.getCode());

        int transferredPacks = 0;
        if (source.getSku().getPackWeightKg().compareTo(BigDecimal.ZERO) > 0 && source.getPackCount() > 0) {
            transferredPacks = qty.divide(source.getSku().getPackWeightKg(), 0, ScaleConstants.ROUNDING_MODE).intValue();
        }
        receiveBatch(
                source.getBatchNumber(),
                source.getSku(),
                toWh,
                toLoc,
                "StockTransfer",
                savedTransfer.getId(),
                source.getReceivedDate(),
                source.getMfgDate(),
                source.getExpiryDate(),
                qty,
                transferredPacks,
                source.getUnitCost(),
                source.getMoisturePercent(),
                source.getQualityStatus(),
                StockTxType.TRANSFER_IN,
                "Transfer from " + source.getWarehouse().getCode()
        );

        InventoryDtos.StockTransferDto dto = toTransferDto(savedTransfer);
        auditService.record("StockTransfer", savedTransfer.getId().toString(), AuditAction.CREATE, null, dto,
                "Transferred " + qty + " kg of " + source.getSku().getCode());
        return dto;
    }

    @Transactional
    public InventoryDtos.StockAdjustmentDto requestAdjustment(InventoryDtos.StockAdjustmentRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        BigDecimal delta = ScaleConstants.weight(request.quantityDelta());
        if (delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new DomainException.BusinessRuleViolationException("Adjustment delta cannot be zero");
        }
        StockBatch batch = batchRepository.findById(request.batchId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Batch not found"));
        if (batch.getRemainingQty().add(delta).compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException.BusinessRuleViolationException("Adjustment would make batch quantity negative");
        }

        StockAdjustment adj = new StockAdjustment();
        adj.setAdjustmentNo("ADJ-" + request.adjustmentDate().getYear() + "-"
                + String.format("%05d", adjustmentRepository.countByTenantId(tenantId) + 1));
        adj.setAdjustmentDate(request.adjustmentDate());
        adj.setBatch(batch);
        adj.setSku(batch.getSku());
        adj.setWarehouse(batch.getWarehouse());
        adj.setQuantityDelta(delta);
        adj.setReason(request.reason().trim());
        adj.setStatus(ApprovalStatus.PENDING);

        StockAdjustment saved = adjustmentRepository.save(adj);
        approvalService.recordPending(ApprovalType.STOCK_ADJUSTMENT, "StockAdjustment", saved.getId(),
                saved.getAdjustmentNo() + ": " + delta + " kg (" + saved.getReason() + ")");
        InventoryDtos.StockAdjustmentDto dto = toAdjustmentDto(saved);
        auditService.record("StockAdjustment", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Requested stock adjustment " + saved.getAdjustmentNo());
        return dto;
    }

    @Transactional
    public InventoryDtos.StockAdjustmentDto approveAdjustment(UUID id, String comments) {
        StockAdjustment adj = adjustmentRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Stock adjustment not found"));
        if (adj.getStatus() != ApprovalStatus.PENDING) {
            throw new DomainException.BusinessRuleViolationException("Adjustment is already " + adj.getStatus());
        }

        StockBatch batch = adj.getBatch();
        BigDecimal delta = adj.getQuantityDelta();
        BigDecimal newQty = batch.getRemainingQty().add(delta);
        if (newQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException.BusinessRuleViolationException("Cannot approve: batch balance would become negative");
        }

        if (delta.compareTo(BigDecimal.ZERO) > 0) {
            batch.setInitialQty(batch.getInitialQty().add(delta));
            batch.setRemainingQty(newQty);
            batch.setStatus(BatchStatus.AVAILABLE);
            batchRepository.save(batch);
            appendTransaction(StockTxType.ADJUSTMENT, adj.getAdjustmentDate(), adj.getSku(), batch, adj.getWarehouse(),
                    batch.getStorageLocation(), delta, BigDecimal.ZERO, batch.getUnitCost(),
                    "StockAdjustment", adj.getId(), adj.getReason());
        } else {
            BigDecimal out = delta.abs();
            deductFromBatch(batch, out);
            appendTransaction(StockTxType.ADJUSTMENT, adj.getAdjustmentDate(), adj.getSku(), batch, adj.getWarehouse(),
                    batch.getStorageLocation(), BigDecimal.ZERO, out, batch.getUnitCost(),
                    "StockAdjustment", adj.getId(), adj.getReason());
        }

        BigDecimal adjValue = ScaleConstants.money(delta.abs().multiply(batch.getUnitCost()));
        if (adjValue.compareTo(BigDecimal.ZERO) > 0) {
            var invAccount = accountingSeedService.requireSystemAccount(inventoryRoleFor(batch.getItemType()));
            var adjAccount = accountingSeedService.requireSystemAccount(SystemAccountRole.INVENTORY_ADJUSTMENT);
            List<AccountingDtos.JournalLineCommand> lines = delta.compareTo(BigDecimal.ZERO) > 0
                    ? List.of(
                    new AccountingDtos.JournalLineCommand(invAccount.getId(), null, null, adjValue, BigDecimal.ZERO, adj.getReason()),
                    new AccountingDtos.JournalLineCommand(adjAccount.getId(), null, null, BigDecimal.ZERO, adjValue, adj.getReason()))
                    : List.of(
                    new AccountingDtos.JournalLineCommand(adjAccount.getId(), null, null, adjValue, BigDecimal.ZERO, adj.getReason()),
                    new AccountingDtos.JournalLineCommand(invAccount.getId(), null, null, BigDecimal.ZERO, adjValue, adj.getReason()));
            JournalEntry je = accountingService.postJournal(adj.getAdjustmentDate(), "STOCK_ADJUSTMENT", adj.getId(),
                    "Stock Adjustment " + adj.getAdjustmentNo(), lines);
            adj.setJournalEntryId(je.getId());
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        adj.setStatus(ApprovalStatus.APPROVED);
        adj.setApprovedBy(auth != null ? auth.getName() : "system");
        adj.setApprovedAt(Instant.now());
        StockAdjustment saved = adjustmentRepository.save(adj);
        approvalService.resolveForReference("StockAdjustment", saved.getId(), ApprovalStatus.APPROVED, comments);
        InventoryDtos.StockAdjustmentDto dto = toAdjustmentDto(saved);
        auditService.record("StockAdjustment", saved.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Approved stock adjustment " + saved.getAdjustmentNo());
        return dto;
    }

    @Transactional
    public InventoryDtos.StockAdjustmentDto rejectAdjustment(UUID id, String comments) {
        StockAdjustment adj = adjustmentRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Stock adjustment not found"));
        if (adj.getStatus() != ApprovalStatus.PENDING) {
            throw new DomainException.BusinessRuleViolationException("Adjustment is already " + adj.getStatus());
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        adj.setStatus(ApprovalStatus.REJECTED);
        adj.setApprovedBy(auth != null ? auth.getName() : "system");
        adj.setApprovedAt(Instant.now());
        StockAdjustment saved = adjustmentRepository.save(adj);
        approvalService.resolveForReference("StockAdjustment", saved.getId(), ApprovalStatus.REJECTED, comments);
        return toAdjustmentDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryDtos.StockBatchDto> listBatches(
            UUID skuId, UUID warehouseId, ItemType itemType, BatchStatus status, Pageable pageable
    ) {
        Specification<StockBatch> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (skuId != null) spec = spec.and((r, _, cb) -> cb.equal(r.get("sku").get("id"), skuId));
        if (warehouseId != null) spec = spec.and((r, _, cb) -> cb.equal(r.get("warehouse").get("id"), warehouseId));
        if (itemType != null) spec = spec.and((r, _, cb) -> cb.equal(r.get("itemType"), itemType));
        if (status != null) spec = spec.and((r, _, cb) -> cb.equal(r.get("status"), status));
        return PageResponse.from(batchRepository.findAll(spec, pageable).map(InventoryService::toBatchDto));
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryDtos.StockTransactionDto> listTransactions(
            UUID skuId, UUID warehouseId, StockTxType txType, Pageable pageable
    ) {
        Specification<StockTransaction> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (skuId != null) spec = spec.and((r, _, cb) -> cb.equal(r.get("sku").get("id"), skuId));
        if (warehouseId != null) spec = spec.and((r, _, cb) -> cb.equal(r.get("warehouse").get("id"), warehouseId));
        if (txType != null) spec = spec.and((r, _, cb) -> cb.equal(r.get("txType"), txType));
        return PageResponse.from(txRepository.findAll(spec, pageable).map(InventoryService::toTxDto));
    }

    @Transactional(readOnly = true)
    public List<InventoryDtos.FinishedGoodsStockRow> getFinishedGoodsSummary() {
        List<StockBatch> batches = batchRepository.findActiveFinishedGoodsBatches();
        record Key(UUID skuId, UUID warehouseId) {}
        record Accumulator(
                Sku sku, Warehouse warehouse,
                BigDecimal releasedKg, long releasedPacks,
                BigDecimal holdKg, long holdPacks,
                BigDecimal value, LocalDate nearestExpiry
        ) {}

        Map<Key, Accumulator> grouped = new LinkedHashMap<>();
        for (StockBatch b : batches) {
            Key k = new Key(b.getSku().getId(), b.getWarehouse().getId());
            boolean released = b.getQualityStatus() == QualityStatus.RELEASED && b.getStatus() == BatchStatus.AVAILABLE;
            BigDecimal batchVal = ScaleConstants.money(b.getRemainingQty().multiply(b.getUnitCost()));
            grouped.compute(k, (_, acc) -> {
                if (acc == null) {
                    return new Accumulator(
                            b.getSku(), b.getWarehouse(),
                            released ? b.getRemainingQty() : ScaleConstants.weight(BigDecimal.ZERO),
                            released ? b.getRemainingPackCount() : 0L,
                            released ? ScaleConstants.weight(BigDecimal.ZERO) : b.getRemainingQty(),
                            released ? 0L : b.getRemainingPackCount(),
                            batchVal,
                            b.getExpiryDate()
                    );
                }
                LocalDate nextExp = acc.nearestExpiry();
                if (b.getExpiryDate() != null && (nextExp == null || b.getExpiryDate().isBefore(nextExp))) {
                    nextExp = b.getExpiryDate();
                }
                return new Accumulator(
                        acc.sku(), acc.warehouse(),
                        released ? acc.releasedKg().add(b.getRemainingQty()) : acc.releasedKg(),
                        released ? acc.releasedPacks() + b.getRemainingPackCount() : acc.releasedPacks(),
                        released ? acc.holdKg() : acc.holdKg().add(b.getRemainingQty()),
                        released ? acc.holdPacks() : acc.holdPacks() + b.getRemainingPackCount(),
                        ScaleConstants.money(acc.value().add(batchVal)),
                        nextExp
                );
            });
        }

        LocalDate today = LocalDate.now();
        return grouped.values().stream()
                .map(a -> {
                    BigDecimal released = ScaleConstants.weight(a.releasedKg());
                    BigDecimal hold = ScaleConstants.weight(a.holdKg());
                    BigDecimal totalQty = released.add(hold);
                    BigDecimal reorder = ScaleConstants.weight(a.sku().getReorderLevelQty());
                    Long daysToExpiry = a.nearestExpiry() != null ? ChronoUnit.DAYS.between(today, a.nearestExpiry()) : null;
                    return new InventoryDtos.FinishedGoodsStockRow(
                            a.sku().getId(),
                            a.sku().getCode(),
                            a.sku().getName(),
                            a.sku().getProduct().getItemType(),
                            a.warehouse().getId(),
                            a.warehouse().getCode(),
                            a.warehouse().getName(),
                            a.sku().getPackWeightKg(),
                            a.sku().getMrp(),
                            released,
                            a.releasedPacks(),
                            hold,
                            a.holdPacks(),
                            a.value(),
                            reorder,
                            reorder.compareTo(BigDecimal.ZERO) > 0 && totalQty.compareTo(reorder) <= 0,
                            a.nearestExpiry(),
                            daysToExpiry
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryDtos.StockBatchDto> listExpiringBatches(int withinDays, Pageable pageable) {
        LocalDate cutoff = LocalDate.now().plusDays(Math.max(1, withinDays));
        Specification<StockBatch> spec = Specification.where((r, _, cb) -> cb.and(
                cb.greaterThan(r.get("remainingQty"), BigDecimal.ZERO),
                cb.notEqual(r.get("qualityStatus"), QualityStatus.REJECTED),
                cb.isNotNull(r.get("expiryDate")),
                cb.lessThanOrEqualTo(r.get("expiryDate"), cutoff)
        ));
        return PageResponse.from(batchRepository.findAll(spec, pageable).map(InventoryService::toBatchDto));
    }

    @Transactional(readOnly = true)
    public List<InventoryDtos.StockSummaryRow> getStockSummary() {
        return batchRepository.summarizeStockOnHand().stream()
                .map(row -> {
                    BigDecimal qty = ScaleConstants.weight((BigDecimal) row[8]);
                    long packs = ((Number) row[9]).longValue();
                    BigDecimal value = ScaleConstants.money((BigDecimal) row[10]);
                    BigDecimal reorder = ScaleConstants.weight((BigDecimal) row[11]);
                    return new InventoryDtos.StockSummaryRow(
                            (UUID) row[0],
                            (String) row[1],
                            (String) row[2],
                            (ItemType) row[3],
                            (UUID) row[4],
                            (String) row[5],
                            (String) row[6],
                            (WarehouseType) row[7],
                            qty,
                            packs,
                            value,
                            reorder,
                            reorder.compareTo(BigDecimal.ZERO) > 0 && qty.compareTo(reorder) <= 0
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<InventoryDtos.StockAdjustmentDto> listAdjustments(Pageable pageable) {
        return PageResponse.from(adjustmentRepository.findAll(pageable).map(InventoryService::toAdjustmentDto));
    }

    public SystemAccountRole inventoryRoleFor(ItemType itemType) {
        return switch (itemType) {
            case RAW_MATERIAL -> SystemAccountRole.RAW_MATERIAL_INVENTORY;
            case PACKAGING_MATERIAL -> SystemAccountRole.PACKAGING_INVENTORY;
            case SEMI_FINISHED -> SystemAccountRole.BULK_FG_INVENTORY;
            case FINISHED_GOOD, BYPRODUCT -> SystemAccountRole.PACKED_FG_INVENTORY;
        };
    }

    private void deductFromBatch(StockBatch batch, BigDecimal qty) {
        BigDecimal next = batch.getRemainingQty().subtract(qty);
        batch.setRemainingQty(next);
        if (batch.getRemainingPackCount() > 0 && batch.getSku().getPackWeightKg().compareTo(BigDecimal.ZERO) > 0) {
            int usedPacks = qty.divide(batch.getSku().getPackWeightKg(), 0, ScaleConstants.ROUNDING_MODE).intValue();
            batch.setRemainingPackCount(Math.max(0, batch.getRemainingPackCount() - usedPacks));
        }
        if (next.compareTo(BigDecimal.ZERO) == 0) {
            batch.setStatus(BatchStatus.EXHAUSTED);
        }
        batchRepository.save(batch);
    }

    private void appendTransaction(
            StockTxType txType, LocalDate txDate, Sku sku, StockBatch batch, Warehouse warehouse,
            StorageLocation location, BigDecimal inwardQty, BigDecimal outwardQty, BigDecimal unitCost,
            String referenceType, UUID referenceId, String remarks
    ) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        BigDecimal balance = ScaleConstants.weight(batchRepository.sumBalance(sku.getId(), warehouse.getId()));
        BigDecimal movedQty = inwardQty.compareTo(BigDecimal.ZERO) > 0 ? inwardQty : outwardQty;

        StockTransaction tx = new StockTransaction();
        tx.setTenantId(tenantId);
        tx.setTxNo("STK-" + txDate.getYear() + "-" + String.format("%06d", txRepository.countByTenantId(tenantId) + 1));
        tx.setTxDate(txDate);
        tx.setTxType(txType);
        tx.setSku(sku);
        tx.setBatch(batch);
        tx.setWarehouse(warehouse);
        tx.setStorageLocation(location);
        tx.setInwardQty(inwardQty);
        tx.setOutwardQty(outwardQty);
        tx.setBalanceAfter(balance);
        tx.setUnitCost(unitCost);
        tx.setTotalValue(ScaleConstants.money(movedQty.multiply(unitCost)));
        tx.setReferenceType(referenceType);
        tx.setReferenceId(referenceId);
        tx.setRemarks(remarks);
        txRepository.saveAndFlush(tx);
    }

    public static InventoryDtos.StockBatchDto toBatchDto(StockBatch b) {
        return new InventoryDtos.StockBatchDto(
                b.getId(), b.getBatchNumber(),
                b.getSku().getId(), b.getSku().getCode(), b.getSku().getName(),
                b.getWarehouse().getId(), b.getWarehouse().getCode(), b.getWarehouse().getName(),
                b.getStorageLocation() != null ? b.getStorageLocation().getId() : null,
                b.getStorageLocation() != null ? b.getStorageLocation().getCode() : null,
                b.getItemType(), b.getSourceType(), b.getSourceId(),
                b.getReceivedDate(), b.getMfgDate(), b.getExpiryDate(),
                b.getInitialQty(), b.getRemainingQty(),
                b.getPackCount(), b.getRemainingPackCount(),
                b.getUnitCost(), b.getMoisturePercent(), b.getQualityStatus(), b.getStatus()
        );
    }

    public static InventoryDtos.StockTransactionDto toTxDto(StockTransaction t) {
        return new InventoryDtos.StockTransactionDto(
                t.getId(), t.getTxNo(), t.getTxDate(), t.getTxType(),
                t.getSku().getId(), t.getSku().getCode(), t.getSku().getName(),
                t.getBatch().getId(), t.getBatch().getBatchNumber(),
                t.getWarehouse().getId(), t.getWarehouse().getCode(),
                t.getInwardQty(), t.getOutwardQty(), t.getBalanceAfter(),
                t.getUnitCost(), t.getTotalValue(), t.getReferenceType(), t.getReferenceId(),
                t.getRemarks(), t.getCreatedAt()
        );
    }

    private static InventoryDtos.StockTransferDto toTransferDto(StockTransfer tr) {
        return new InventoryDtos.StockTransferDto(
                tr.getId(), tr.getTransferNo(), tr.getTransferDate(),
                tr.getSku().getId(), tr.getSku().getCode(), tr.getSourceBatch().getBatchNumber(),
                tr.getFromWarehouse().getId(), tr.getFromWarehouse().getCode(),
                tr.getToWarehouse().getId(), tr.getToWarehouse().getCode(),
                tr.getQuantity(), tr.getRemarks()
        );
    }

    private static InventoryDtos.StockAdjustmentDto toAdjustmentDto(StockAdjustment a) {
        return new InventoryDtos.StockAdjustmentDto(
                a.getId(), a.getAdjustmentNo(), a.getAdjustmentDate(),
                a.getBatch().getId(), a.getBatch().getBatchNumber(),
                a.getSku().getId(), a.getSku().getCode(),
                a.getWarehouse().getId(), a.getWarehouse().getCode(),
                a.getQuantityDelta(), a.getReason(), a.getStatus(),
                a.getApprovedBy(), a.getApprovedAt(), a.getJournalEntryId()
        );
    }
}
