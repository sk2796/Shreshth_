package com.shreshth.erp.packing;

import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.inventory.InventoryDtos;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.StockBatch;
import com.shreshth.erp.inventory.StockBatchRepository;
import com.shreshth.erp.jobwork.JobWorkMaterialIssue;
import com.shreshth.erp.jobwork.JobWorkOrder;
import com.shreshth.erp.jobwork.JobWorkOrderRepository;
import com.shreshth.erp.packagingjobwork.PackagingJobWorkIssue;
import com.shreshth.erp.packagingjobwork.PackagingJobWorkOrder;
import com.shreshth.erp.packagingjobwork.PackagingJobWorkOrderRepository;
import com.shreshth.erp.procurement.entity.GoodsReceipt;
import com.shreshth.erp.procurement.repository.GoodsReceiptRepository;
import com.shreshth.erp.production.ProductionMaterialIssue;
import com.shreshth.erp.production.ProductionOrder;
import com.shreshth.erp.production.ProductionOrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Traces any finished goods, bulk, or raw stock batch backward through packing,
 * outsourced job-work, in-house milling, and raw grain procurement GRNs.
 */
@Service
public class BatchTraceabilityService {

    public record TraceLinkDto(
            String stage,
            String documentNo,
            LocalDate eventDate,
            String detail,
            String skuCode,
            String batchNumber,
            BigDecimal quantity,
            UUID batchId
    ) {}

    public record BatchTraceabilityDto(
            InventoryDtos.StockBatchDto batch,
            List<TraceLinkDto> lineage
    ) {}

    private final StockBatchRepository stockBatchRepository;
    private final PackingOrderRepository packingOrderRepository;
    private final PackagingJobWorkOrderRepository pkgJobWorkRepository;
    private final ProductionOrderRepository productionOrderRepository;
    private final JobWorkOrderRepository jobWorkOrderRepository;
    private final GoodsReceiptRepository grnRepository;

    public BatchTraceabilityService(
            StockBatchRepository stockBatchRepository,
            PackingOrderRepository packingOrderRepository,
            PackagingJobWorkOrderRepository pkgJobWorkRepository,
            ProductionOrderRepository productionOrderRepository,
            JobWorkOrderRepository jobWorkOrderRepository,
            GoodsReceiptRepository grnRepository
    ) {
        this.stockBatchRepository = stockBatchRepository;
        this.packingOrderRepository = packingOrderRepository;
        this.pkgJobWorkRepository = pkgJobWorkRepository;
        this.productionOrderRepository = productionOrderRepository;
        this.jobWorkOrderRepository = jobWorkOrderRepository;
        this.grnRepository = grnRepository;
    }

    @Transactional(readOnly = true)
    public BatchTraceabilityDto traceBackward(UUID batchId) {
        StockBatch root = stockBatchRepository.findById(batchId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Stock batch not found"));
        List<TraceLinkDto> lineage = new ArrayList<>();
        Set<UUID> visitedBatches = new HashSet<>();
        walkBatch(root, lineage, visitedBatches);
        return new BatchTraceabilityDto(InventoryService.toBatchDto(root), lineage);
    }

    private void walkBatch(StockBatch batch, List<TraceLinkDto> lineage, Set<UUID> visitedBatches) {
        if (batch == null || !visitedBatches.add(batch.getId())) {
            return;
        }
        String srcType = batch.getSourceType();
        UUID srcId = batch.getSourceId();

        if ("PackingOrder".equals(srcType) && srcId != null) {
            packingOrderRepository.findById(srcId).ifPresent(pkg -> {
                lineage.add(new TraceLinkDto(
                        "PACKING_IN_HOUSE", pkg.getPackingNo(), pkg.getPackingDate(),
                        "Packed " + pkg.getActualPackCount() + " packs (" + pkg.getPackingLossKg() + " kg loss)",
                        pkg.getTargetSku().getCode(), batch.getBatchNumber(), pkg.getPackedEquivalentKg(), batch.getId()));
                if (pkg.getSourceBatch() != null) {
                    walkBatch(pkg.getSourceBatch(), lineage, visitedBatches);
                } else if (pkg.getProductionOrder() != null) {
                    walkProductionOrder(pkg.getProductionOrder(), lineage, visitedBatches);
                }
            });
            return;
        }

        if ("PackagingJobWorkReceipt".equals(srcType) && srcId != null) {
            pkgJobWorkRepository.findById(srcId).ifPresent(pjw -> {
                lineage.add(new TraceLinkDto(
                        "PACKING_OUTSOURCED", pjw.getOrderNo(), pjw.getOrderDate(),
                        "Contractor: " + pjw.getContractor().getName() + " (" + pjw.getReceivedPackCount() + " packs)",
                        pjw.getTargetSku().getCode(), batch.getBatchNumber(), pjw.getReceivedEquivalentKg(), batch.getId()));
                for (PackagingJobWorkIssue issue : pjw.getIssues()) {
                    if ("BULK".equals(issue.getMaterialType())) {
                        walkBatch(issue.getSourceBatch(), lineage, visitedBatches);
                    }
                }
            });
            return;
        }

        if ("ProductionOrder".equals(srcType) && srcId != null) {
            productionOrderRepository.findById(srcId).ifPresent(po ->
                    walkProductionOrder(po, lineage, visitedBatches));
            return;
        }

        if ("JobWorkReceipt".equals(srcType) && srcId != null) {
            jobWorkOrderRepository.findById(srcId).ifPresent(jw -> {
                lineage.add(new TraceLinkDto(
                        "MILLING_OUTSOURCED", jw.getOrderNo(), jw.getOrderDate(),
                        "Job Worker: " + jw.getJobWorker().getName() + " (loss " + jw.getProcessLossKg() + " kg)",
                        jw.getOutputSku().getCode(), batch.getBatchNumber(), jw.getReceivedOutputKg(), batch.getId()));
                for (JobWorkMaterialIssue issue : jw.getIssues()) {
                    walkBatch(issue.getSourceBatch(), lineage, visitedBatches);
                }
            });
            return;
        }

        if ("GoodsReceipt".equals(srcType) && srcId != null) {
            GoodsReceipt grn = grnRepository.findById(srcId).orElse(null);
            String docNo = grn != null ? grn.getGrnNo() : batch.getBatchNumber();
            String vendor = grn != null ? grn.getVendor().getName() : "Vendor GRN";
            lineage.add(new TraceLinkDto(
                    "PROCUREMENT_GRN", docNo, batch.getReceivedDate(),
                    "Received from " + vendor + (batch.getMoisturePercent() != null ? " (moisture " + batch.getMoisturePercent() + "%)" : ""),
                    batch.getSku().getCode(), batch.getBatchNumber(), batch.getInitialQty(), batch.getId()));
            return;
        }

        lineage.add(new TraceLinkDto(
                srcType != null ? srcType.toUpperCase() : "STOCK_BATCH",
                batch.getBatchNumber(), batch.getReceivedDate(),
                "Warehouse " + batch.getWarehouse().getCode(),
                batch.getSku().getCode(), batch.getBatchNumber(), batch.getInitialQty(), batch.getId()));
    }

    private void walkProductionOrder(ProductionOrder po, List<TraceLinkDto> lineage, Set<UUID> visitedBatches) {
        lineage.add(new TraceLinkDto(
                "MILLING_IN_HOUSE", po.getBatchNumber(), po.getProductionDate(),
                "Yield " + po.getYieldPercent() + "% (wastage " + po.getWastageKg() + " kg)",
                po.getOutputSku().getCode(), po.getBatchNumber(), po.getFlourOutputKg(), null));
        for (ProductionMaterialIssue issue : po.getMaterialIssues()) {
            walkBatch(issue.getBatch(), lineage, visitedBatches);
        }
    }
}
