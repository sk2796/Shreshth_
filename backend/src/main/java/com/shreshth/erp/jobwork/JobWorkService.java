package com.shreshth.erp.jobwork;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.accounting.AccountingSeedService;
import com.shreshth.erp.accounting.AccountingService;
import com.shreshth.erp.accounting.JournalEntry;
import com.shreshth.erp.accounting.SystemAccountRole;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.InventoryDtos;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.QualityStatus;
import com.shreshth.erp.inventory.StockBatch;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class JobWorkService {

    private final JobWorkOrderRepository orderRepository;
    private final JobWorkMaterialIssueRepository issueRepository;
    private final JobWorkReceiptRepository receiptRepository;
    private final FarmerRepository vendorRepository;
    private final WarehouseRepository warehouseRepository;
    private final SkuRepository skuRepository;
    private final InventoryService inventoryService;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final AuditService auditService;

    public JobWorkService(
            JobWorkOrderRepository orderRepository,
            JobWorkMaterialIssueRepository issueRepository,
            JobWorkReceiptRepository receiptRepository,
            FarmerRepository vendorRepository,
            WarehouseRepository warehouseRepository,
            SkuRepository skuRepository,
            InventoryService inventoryService,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            AuditService auditService
    ) {
        this.orderRepository = orderRepository;
        this.issueRepository = issueRepository;
        this.receiptRepository = receiptRepository;
        this.vendorRepository = vendorRepository;
        this.warehouseRepository = warehouseRepository;
        this.skuRepository = skuRepository;
        this.inventoryService = inventoryService;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<JobWorkDtos.JobWorkOrderDto> list(String status, Pageable pageable) {
        Specification<JobWorkOrder> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (status != null && !status.isBlank()) {
            spec = spec.and((r, _, cb) -> cb.equal(r.get("status"), status.trim().toUpperCase()));
        }
        return PageResponse.from(orderRepository.findAll(spec, pageable).map(JobWorkService::toDto));
    }

    @Transactional(readOnly = true)
    public JobWorkDtos.JobWorkOrderDto get(UUID id) {
        return toDto(findOrThrow(id));
    }

    @Transactional
    public JobWorkDtos.JobWorkOrderDto create(JobWorkDtos.CreateJobWorkOrderRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Farmer jobWorker = vendorRepository.findById(request.jobWorkerId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Job worker not found"));
        Warehouse virtualWh = warehouseRepository.findById(request.virtualWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Virtual warehouse not found"));
        if (virtualWh.getWarehouseType() != WarehouseType.VIRTUAL_JOB_WORKER) {
            throw new DomainException.BusinessRuleViolationException(
                    "Job-work warehouse must be of type VIRTUAL_JOB_WORKER");
        }
        Sku inputSku = skuRepository.findById(request.inputSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Input SKU not found"));
        Sku outputSku = skuRepository.findById(request.outputSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Output SKU not found"));
        Sku byproductSku = request.byproductSkuId() != null
                ? skuRepository.findById(request.byproductSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Byproduct SKU not found"))
                : null;

        JobWorkOrder order = new JobWorkOrder();
        order.setOrderNo("JW-" + request.orderDate().getYear() + "-"
                + String.format("%05d", orderRepository.countByTenantId(tenantId) + 1));
        order.setOrderDate(request.orderDate());
        order.setExpectedReturnDate(request.expectedReturnDate());
        order.setJobWorker(jobWorker);
        order.setVirtualWarehouse(virtualWh);
        order.setInputSku(inputSku);
        order.setOutputSku(outputSku);
        order.setByproductSku(byproductSku);
        order.setPlannedSendKg(request.plannedSendKg());
        order.setJobWorkRatePerKg(request.jobWorkRatePerKg());
        order.setStatus("OPEN");
        order.setRemarks(request.remarks());

        JobWorkOrder saved = orderRepository.save(order);
        JobWorkDtos.JobWorkOrderDto dto = toDto(saved);
        auditService.record("JobWorkOrder", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created job-work order " + saved.getOrderNo());
        return dto;
    }

    @Transactional
    public JobWorkDtos.JobWorkOrderDto issueMaterial(UUID orderId, JobWorkDtos.IssueToJobWorkerRequest request) {
        JobWorkOrder order = findOrThrow(orderId);
        if ("RECONCILED".equals(order.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("Job-work order is already reconciled");
        }
        Warehouse fromWh = warehouseRepository.findById(request.fromWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Source warehouse not found"));
        if (fromWh.getId().equals(order.getVirtualWarehouse().getId())) {
            throw new DomainException.BusinessRuleViolationException("Source warehouse cannot be the virtual job-work warehouse");
        }

        BigDecimal qty = ScaleConstants.weight(request.quantityKg());
        // Material sent to job worker is NOT a sale: transfer via FIFO into virtual job-worker warehouse
        List<InventoryDtos.ConsumedBatchSlice> slices = inventoryService.consumeFifo(
                order.getInputSku().getId(),
                fromWh.getId(),
                qty,
                request.issueDate(),
                StockTxType.JOBWORK_ISSUE,
                "JobWorkOrder",
                order.getId(),
                "Job-work challan for " + order.getOrderNo() + " (" + order.getJobWorker().getName() + ")",
                false
        );

        long nextChallanSeq = issueRepository.countByTenantId(order.getTenantId()) + 1;
        for (InventoryDtos.ConsumedBatchSlice slice : slices) {
            String challanNo = "JWC-" + request.issueDate().getYear() + "-"
                    + String.format("%05d", nextChallanSeq++);
            StockBatch virtualBatch = inventoryService.receiveBatch(
                    slice.batch().getBatchNumber() + "-JW",
                    order.getInputSku(),
                    order.getVirtualWarehouse(),
                    null,
                    "JobWorkIssue",
                    order.getId(),
                    request.issueDate(),
                    slice.batch().getMfgDate(),
                    slice.batch().getExpiryDate(),
                    slice.quantityConsumed(),
                    0,
                    slice.unitCost(),
                    slice.batch().getMoisturePercent(),
                    QualityStatus.RELEASED,
                    StockTxType.JOBWORK_ISSUE,
                    "Held at job worker " + order.getJobWorker().getName() + " (" + challanNo + ")"
            );

            JobWorkMaterialIssue issue = new JobWorkMaterialIssue();
            issue.setTenantId(order.getTenantId());
            issue.setJobWorkOrder(order);
            issue.setChallanNo(challanNo);
            issue.setIssueDate(request.issueDate());
            issue.setFromWarehouse(fromWh);
            issue.setSourceBatch(slice.batch());
            issue.setVirtualBatch(virtualBatch);
            issue.setSku(order.getInputSku());
            issue.setIssuedQty(slice.quantityConsumed());
            issue.setUnitCost(slice.unitCost());
            issue.setLineCost(slice.totalCost());
            order.getIssues().add(issue);
        }

        order.setSentKg(order.getSentKg().add(qty));
        if ("OPEN".equals(order.getStatus())) {
            order.setStatus("ISSUED");
        }
        JobWorkOrder saved = orderRepository.saveAndFlush(order);
        JobWorkDtos.JobWorkOrderDto dto = toDto(saved);
        auditService.record("JobWorkOrder", saved.getId().toString(), AuditAction.UPDATE, null, dto,
                "Issued " + qty + " kg to job worker on " + saved.getOrderNo());
        return dto;
    }

    @Transactional
    public JobWorkDtos.JobWorkOrderDto receiveProcessed(UUID orderId, JobWorkDtos.ReceiveFromJobWorkerRequest request) {
        JobWorkOrder order = findOrThrow(orderId);
        if ("OPEN".equals(order.getStatus()) || order.getSentKg().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Material must be issued before recording receipt");
        }
        if ("RECONCILED".equals(order.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("Job-work order is already reconciled");
        }

        Warehouse toWh = warehouseRepository.findById(request.toWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Destination warehouse not found"));
        Warehouse bpWh = request.byproductWarehouseId() != null
                ? warehouseRepository.findById(request.byproductWarehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Byproduct warehouse not found"))
                : toWh;

        BigDecimal remainingAtJw = balanceAtJobWorker(order);
        BigDecimal outputQty = ScaleConstants.weight(request.outputQty());
        BigDecimal scrapQty = ScaleConstants.weight(request.returnedScrapQty());
        BigDecimal rejectedQty = ScaleConstants.weight(request.rejectedQty());
        BigDecimal accounted = outputQty.add(scrapQty).add(rejectedQty);

        BigDecimal lossQty;
        if (request.reconcileFinal()) {
            lossQty = ScaleConstants.weight(remainingAtJw.subtract(accounted));
            if (lossQty.compareTo(BigDecimal.ZERO) < 0) {
                throw new DomainException.BusinessRuleViolationException(
                        "Output + scrap + rejected (" + accounted + " kg) exceeds remaining job-work balance (" + remainingAtJw + " kg)");
            }
        } else {
            lossQty = ScaleConstants.weight(request.processLossQty() != null ? request.processLossQty() : BigDecimal.ZERO);
        }

        BigDecimal totalReconciled = accounted.add(lossQty);
        if (totalReconciled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Receipt quantities must be positive");
        }
        if (totalReconciled.compareTo(remainingAtJw) > 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "Reconciled quantity (" + totalReconciled + " kg) exceeds remaining at job worker (" + remainingAtJw + " kg)");
        }

        // Consume reconciled quantity from virtual job-worker location
        List<InventoryDtos.ConsumedBatchSlice> consumedFromVirtual = inventoryService.consumeFifo(
                order.getInputSku().getId(),
                order.getVirtualWarehouse().getId(),
                totalReconciled,
                request.receiptDate(),
                StockTxType.JOBWORK_RECEIPT,
                "JobWorkOrder",
                order.getId(),
                "Reconciled from job worker " + order.getOrderNo(),
                false
        );

        BigDecimal consumedRawCost = consumedFromVirtual.stream()
                .map(InventoryDtos.ConsumedBatchSlice::totalCost)
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);

        BigDecimal charges = request.jobWorkChargesOverride() != null
                ? ScaleConstants.money(request.jobWorkChargesOverride())
                : ScaleConstants.money(outputQty.multiply(order.getJobWorkRatePerKg()));

        BigDecimal totalOutputValue = ScaleConstants.money(consumedRawCost.add(charges));
        BigDecimal unitCost = outputQty.compareTo(BigDecimal.ZERO) > 0
                ? totalOutputValue.divide(outputQty, ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE)
                : ScaleConstants.money(BigDecimal.ZERO);

        String receiptNo = "JWR-" + request.receiptDate().getYear() + "-"
                + String.format("%05d", receiptRepository.countByTenantId(order.getTenantId()) + 1);

        String qc = request.qualityStatus().trim().toUpperCase();
        QualityStatus batchQuality = switch (qc) {
            case "PASSED" -> QualityStatus.RELEASED;
            case "HOLD" -> QualityStatus.HOLD;
            case "REJECTED" -> QualityStatus.REJECTED;
            default -> throw new DomainException.BusinessRuleViolationException("Invalid qualityStatus: " + qc);
        };

        if (outputQty.compareTo(BigDecimal.ZERO) > 0) {
            inventoryService.receiveBatch(
                    receiptNo,
                    order.getOutputSku(),
                    toWh,
                    null,
                    "JobWorkReceipt",
                    order.getId(),
                    request.receiptDate(),
                    request.receiptDate(),
                    request.expiryDate(),
                    outputQty,
                    0,
                    unitCost,
                    null,
                    batchQuality,
                    StockTxType.JOBWORK_RECEIPT,
                    "Job-work output " + order.getOrderNo() + " from " + order.getJobWorker().getName()
            );
        }

        if (scrapQty.compareTo(BigDecimal.ZERO) > 0 && order.getByproductSku() != null) {
            inventoryService.receiveBatch(
                    receiptNo + "-SCRAP",
                    order.getByproductSku(),
                    bpWh,
                    null,
                    "JobWorkReceipt",
                    order.getId(),
                    request.receiptDate(),
                    request.receiptDate(),
                    null,
                    scrapQty,
                    0,
                    ScaleConstants.money(BigDecimal.ZERO),
                    null,
                    QualityStatus.RELEASED,
                    StockTxType.JOBWORK_RECEIPT,
                    "Returned scrap/by-product from " + order.getOrderNo()
            );
        }

        UUID journalId = null;
        if (totalOutputValue.compareTo(BigDecimal.ZERO) > 0) {
            var bulkFgAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.BULK_FG_INVENTORY);
            var rawAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.RAW_MATERIAL_INVENTORY);
            var vendorPayableAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.VENDOR_PAYABLE);

            List<AccountingDtos.JournalLineCommand> lines = new ArrayList<>();
            lines.add(new AccountingDtos.JournalLineCommand(bulkFgAcc.getId(), null, null,
                    totalOutputValue, BigDecimal.ZERO, "Job-work output " + receiptNo));
            if (consumedRawCost.compareTo(BigDecimal.ZERO) > 0) {
                lines.add(new AccountingDtos.JournalLineCommand(rawAcc.getId(), null, null,
                        BigDecimal.ZERO, consumedRawCost, "Raw material processed at job worker " + receiptNo));
            }
            if (charges.compareTo(BigDecimal.ZERO) > 0) {
                lines.add(new AccountingDtos.JournalLineCommand(vendorPayableAcc.getId(), "VENDOR", order.getJobWorker().getId(),
                        BigDecimal.ZERO, charges, "Job-work charges payable " + receiptNo));
            }
            JournalEntry je = accountingService.postJournal(
                    request.receiptDate(), "JOBWORK_RECEIPT", order.getId(),
                    "Job-Work Receipt " + receiptNo + " (" + order.getJobWorker().getName() + ")", lines);
            journalId = je.getId();
        }

        JobWorkReceipt receipt = new JobWorkReceipt();
        receipt.setTenantId(order.getTenantId());
        receipt.setReceiptNo(receiptNo);
        receipt.setJobWorkOrder(order);
        receipt.setReceiptDate(request.receiptDate());
        receipt.setToWarehouse(toWh);
        receipt.setByproductWarehouse(bpWh);
        receipt.setOutputQty(outputQty);
        receipt.setReturnedScrapQty(scrapQty);
        receipt.setRejectedQty(rejectedQty);
        receipt.setProcessLossQty(lossQty);
        receipt.setJobWorkCharges(charges);
        receipt.setOutputUnitCost(unitCost);
        receipt.setQualityStatus(qc);
        receipt.setJournalEntryId(journalId);
        receipt.setRemarks(request.remarks());
        order.getReceipts().add(receipt);

        order.setReceivedOutputKg(order.getReceivedOutputKg().add(outputQty));
        order.setReturnedScrapKg(order.getReturnedScrapKg().add(scrapQty));
        order.setRejectedKg(order.getRejectedKg().add(rejectedQty));
        order.setProcessLossKg(order.getProcessLossKg().add(lossQty));
        order.setTotalCharges(order.getTotalCharges().add(charges));

        BigDecimal newBalance = balanceAtJobWorker(order);
        order.setStatus(newBalance.compareTo(BigDecimal.ZERO) == 0 ? "RECONCILED" : "PARTIALLY_RECEIVED");
        JobWorkOrder saved = orderRepository.saveAndFlush(order);

        JobWorkDtos.JobWorkOrderDto dto = toDto(saved);
        auditService.record("JobWorkOrder", saved.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Recorded job-work receipt " + receiptNo + " (balance=" + newBalance + " kg)");
        return dto;
    }

    private static BigDecimal balanceAtJobWorker(JobWorkOrder o) {
        return ScaleConstants.weight(o.getSentKg()
                .subtract(o.getReceivedOutputKg())
                .subtract(o.getReturnedScrapKg())
                .subtract(o.getRejectedKg())
                .subtract(o.getProcessLossKg()));
    }

    private JobWorkOrder findOrThrow(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Job-work order not found"));
    }

    public static JobWorkDtos.JobWorkOrderDto toDto(JobWorkOrder o) {
        var issues = o.getIssues().stream()
                .map(i -> new JobWorkDtos.IssueDto(
                        i.getId(), i.getChallanNo(), i.getIssueDate(),
                        i.getFromWarehouse().getCode(), i.getSourceBatch().getBatchNumber(),
                        i.getIssuedQty(), i.getUnitCost(), i.getLineCost()))
                .toList();
        var receipts = o.getReceipts().stream()
                .map(r -> new JobWorkDtos.ReceiptDto(
                        r.getId(), r.getReceiptNo(), r.getReceiptDate(), r.getToWarehouse().getCode(),
                        r.getOutputQty(), r.getReturnedScrapQty(), r.getRejectedQty(), r.getProcessLossQty(),
                        r.getJobWorkCharges(), r.getOutputUnitCost(), r.getQualityStatus(), r.getRemarks()))
                .toList();
        return new JobWorkDtos.JobWorkOrderDto(
                o.getId(), o.getOrderNo(), o.getOrderDate(), o.getExpectedReturnDate(),
                o.getJobWorker().getId(), o.getJobWorker().getCode(), o.getJobWorker().getName(),
                o.getVirtualWarehouse().getId(), o.getVirtualWarehouse().getCode(),
                o.getInputSku().getId(), o.getInputSku().getCode(),
                o.getOutputSku().getId(), o.getOutputSku().getCode(),
                o.getByproductSku() != null ? o.getByproductSku().getId() : null,
                o.getByproductSku() != null ? o.getByproductSku().getCode() : null,
                o.getPlannedSendKg(), o.getSentKg(),
                o.getReceivedOutputKg(), o.getReturnedScrapKg(), o.getRejectedKg(), o.getProcessLossKg(),
                balanceAtJobWorker(o),
                o.getJobWorkRatePerKg(), o.getTotalCharges(), o.getStatus(), o.getRemarks(),
                issues, receipts
        );
    }
}
