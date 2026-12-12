package com.shreshth.erp.procurement.service;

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
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.StockBatch;
import com.shreshth.erp.inventory.StockBatchRepository;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.ItemType;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.TaxRate;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.TaxRateRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.entity.GoodsReceipt;
import com.shreshth.erp.procurement.entity.GoodsReceiptLine;
import com.shreshth.erp.procurement.entity.PurchaseInvoice;
import com.shreshth.erp.procurement.entity.PurchaseInvoiceLine;
import com.shreshth.erp.procurement.entity.PurchaseOrder;
import com.shreshth.erp.procurement.entity.PurchaseReturn;
import com.shreshth.erp.procurement.entity.PurchaseReturnLine;
import com.shreshth.erp.procurement.repository.GoodsReceiptRepository;
import com.shreshth.erp.procurement.repository.PurchaseInvoiceRepository;
import com.shreshth.erp.procurement.repository.PurchaseOrderRepository;
import com.shreshth.erp.procurement.repository.PurchaseReturnRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PurchaseInvoiceService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final PurchaseInvoiceRepository invoiceRepository;
    private final PurchaseReturnRepository returnRepository;
    private final PurchaseOrderRepository poRepository;
    private final GoodsReceiptRepository grnRepository;
    private final FarmerRepository vendorRepository;
    private final SkuRepository skuRepository;
    private final TaxRateRepository taxRateRepository;
    private final WarehouseRepository warehouseRepository;
    private final StockBatchRepository batchRepository;
    private final InventoryService inventoryService;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final ApprovalService approvalService;
    private final AuditService auditService;

    public PurchaseInvoiceService(
            PurchaseInvoiceRepository invoiceRepository,
            PurchaseReturnRepository returnRepository,
            PurchaseOrderRepository poRepository,
            GoodsReceiptRepository grnRepository,
            FarmerRepository vendorRepository,
            SkuRepository skuRepository,
            TaxRateRepository taxRateRepository,
            WarehouseRepository warehouseRepository,
            StockBatchRepository batchRepository,
            InventoryService inventoryService,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            ApprovalService approvalService,
            AuditService auditService
    ) {
        this.invoiceRepository = invoiceRepository;
        this.returnRepository = returnRepository;
        this.poRepository = poRepository;
        this.grnRepository = grnRepository;
        this.vendorRepository = vendorRepository;
        this.skuRepository = skuRepository;
        this.taxRateRepository = taxRateRepository;
        this.warehouseRepository = warehouseRepository;
        this.batchRepository = batchRepository;
        this.inventoryService = inventoryService;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.approvalService = approvalService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProcurementDtos.PurchaseInvoiceDto> listInvoices(Pageable pageable) {
        return PageResponse.from(invoiceRepository.findAll(pageable).map(PurchaseInvoiceService::toInvoiceDto));
    }

    @Transactional
    public ProcurementDtos.PurchaseInvoiceDto createAndPostInvoice(ProcurementDtos.PurchaseInvoiceRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Farmer vendor = vendorRepository.findById(request.vendorId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Vendor not found"));
        PurchaseOrder po = request.poId() != null
                ? poRepository.findById(request.poId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("PO not found"))
                : null;
        GoodsReceipt grn = request.grnId() != null
                ? grnRepository.findById(request.grnId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("GRN not found"))
                : null;
        if (grn != null && !"POSTED".equals(grn.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("GRN must be POSTED before invoicing");
        }

        PurchaseInvoice invoice = new PurchaseInvoice();
        invoice.setInvoiceNo("PINV-" + request.invoiceDate().getYear() + "-"
                + String.format("%05d", invoiceRepository.countByTenantId(tenantId) + 1));
        invoice.setVendorInvoiceNo(request.vendorInvoiceNo().trim());
        invoice.setInvoiceDate(request.invoiceDate());
        LocalDate dueDate = request.dueDate() != null
                ? request.dueDate()
                : request.invoiceDate().plusDays(vendor.getPaymentTermsDays());
        invoice.setDueDate(dueDate);
        invoice.setVendor(vendor);
        invoice.setPurchaseOrder(po);
        invoice.setGoodsReceipt(grn);
        invoice.setInterState(request.interState());

        BigDecimal totalTaxable = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal totalCgst = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal totalSgst = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal totalIgst = ScaleConstants.money(BigDecimal.ZERO);
        Map<SystemAccountRole, BigDecimal> inventoryBuckets = new LinkedHashMap<>();
        boolean rateDiscrepancy = false;

        for (ProcurementDtos.PurchaseInvoiceLineRequest lr : request.lines()) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found: " + lr.skuId()));
            TaxRate taxRate = taxRateRepository.findById(lr.taxRateId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tax rate not found: " + lr.taxRateId()));

            BigDecimal qty = ScaleConstants.weight(lr.quantity());
            BigDecimal rate = ScaleConstants.money(lr.rate());

            GoodsReceiptLine grnLine = null;
            if (lr.grnLineId() != null) {
                if (grn == null) {
                    throw new DomainException.BusinessRuleViolationException("grnId is required when referencing grnLineId");
                }
                grnLine = grn.getLines().stream()
                        .filter(gl -> gl.getId().equals(lr.grnLineId()))
                        .findFirst()
                        .orElseThrow(() -> new DomainException.ResourceNotFoundException("GRN line not found"));
                BigDecimal remainingToInvoice = grnLine.getAcceptedQty().subtract(grnLine.getInvoicedQty());
                if (qty.compareTo(remainingToInvoice) > 0) {
                    throw new DomainException.BusinessRuleViolationException(
                            "Invoice quantity exceeds un-invoiced GRN accepted quantity (" + remainingToInvoice + ")");
                }
                grnLine.setInvoicedQty(grnLine.getInvoicedQty().add(qty));
                if (rate.compareTo(grnLine.getUnitRate()) != 0) {
                    rateDiscrepancy = true;
                }
            }

            BigDecimal taxable = ScaleConstants.money(qty.multiply(rate));
            BigDecimal cgst = BigDecimal.ZERO;
            BigDecimal sgst = BigDecimal.ZERO;
            BigDecimal igst = BigDecimal.ZERO;
            if (request.interState()) {
                igst = ScaleConstants.money(taxable.multiply(taxRate.getIgstPercent())
                        .divide(HUNDRED, ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE));
            } else {
                cgst = ScaleConstants.money(taxable.multiply(taxRate.getCgstPercent())
                        .divide(HUNDRED, ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE));
                sgst = ScaleConstants.money(taxable.multiply(taxRate.getSgstPercent())
                        .divide(HUNDRED, ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE));
            }
            BigDecimal lineTotal = taxable.add(cgst).add(sgst).add(igst);

            PurchaseInvoiceLine line = new PurchaseInvoiceLine();
            line.setTenantId(tenantId);
            line.setInvoice(invoice);
            line.setGrnLine(grnLine);
            line.setSku(sku);
            line.setQuantity(qty);
            line.setRate(rate);
            line.setTaxableAmount(taxable);
            line.setTaxRate(taxRate);
            line.setCgstAmount(cgst);
            line.setSgstAmount(sgst);
            line.setIgstAmount(igst);
            line.setLineTotal(lineTotal);
            invoice.getLines().add(line);

            totalTaxable = totalTaxable.add(taxable);
            totalCgst = totalCgst.add(cgst);
            totalSgst = totalSgst.add(sgst);
            totalIgst = totalIgst.add(igst);

            SystemAccountRole invRole = inventoryService.inventoryRoleFor(sku.getProduct().getItemType());
            inventoryBuckets.merge(invRole, taxable, BigDecimal::add);
        }

        BigDecimal freight = ScaleConstants.money(request.freightAmount());
        BigDecimal other = ScaleConstants.money(request.otherCharges());
        BigDecimal totalGst = totalCgst.add(totalSgst).add(totalIgst);
        BigDecimal grandTotal = totalTaxable.add(totalGst).add(freight).add(other);

        invoice.setTaxableAmount(totalTaxable);
        invoice.setCgstAmount(totalCgst);
        invoice.setSgstAmount(totalSgst);
        invoice.setIgstAmount(totalIgst);
        invoice.setFreightAmount(freight);
        invoice.setOtherCharges(other);
        invoice.setTotalAmount(grandTotal);
        invoice.setPaidAmount(ScaleConstants.money(BigDecimal.ZERO));
        invoice.setStatus("POSTED");
        invoice.setHasRateDiscrepancy(rateDiscrepancy);

        PurchaseInvoice saved = invoiceRepository.save(invoice);

        // Post balanced double-entry journal: Debit Inventory (+ freight/charges), Debit Input GST, Credit Vendor Payable
        List<AccountingDtos.JournalLineCommand> jLines = new ArrayList<>();
        boolean firstBucket = true;
        for (Map.Entry<SystemAccountRole, BigDecimal> entry : inventoryBuckets.entrySet()) {
            BigDecimal debitAmt = entry.getValue();
            if (firstBucket) {
                debitAmt = debitAmt.add(freight).add(other);
                firstBucket = false;
            }
            var acc = accountingSeedService.requireSystemAccount(entry.getKey());
            jLines.add(new AccountingDtos.JournalLineCommand(
                    acc.getId(), null, null, debitAmt, BigDecimal.ZERO,
                    "Purchase invoice " + saved.getInvoiceNo()));
        }
        if (totalGst.compareTo(BigDecimal.ZERO) > 0) {
            var inputGstAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.INPUT_GST);
            jLines.add(new AccountingDtos.JournalLineCommand(
                    inputGstAcc.getId(), null, null, totalGst, BigDecimal.ZERO,
                    "Input GST on " + saved.getInvoiceNo()));
        }
        var vendorPayableAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.VENDOR_PAYABLE);
        jLines.add(new AccountingDtos.JournalLineCommand(
                vendorPayableAcc.getId(), "VENDOR", vendor.getId(), BigDecimal.ZERO, grandTotal,
                "Payable to " + vendor.getName()));

        JournalEntry je = accountingService.postJournal(
                saved.getInvoiceDate(), "PURCHASE_INVOICE", saved.getId(),
                "Purchase Invoice " + saved.getInvoiceNo() + " (" + vendor.getName() + ")", jLines);
        saved.setJournalEntryId(je.getId());
        saved = invoiceRepository.save(saved);

        if (totalGst.compareTo(BigDecimal.ZERO) > 0 || totalTaxable.compareTo(BigDecimal.ZERO) > 0) {
            String primaryHsn = saved.getLines().getFirst().getSku().getProduct().getHsnCode();
            accountingService.recordTaxTransaction(
                    je, "INPUT", "PurchaseInvoice", saved.getId(), saved.getInvoiceDate(),
                    primaryHsn, totalTaxable, totalCgst, totalSgst, totalIgst);
        }

        if (rateDiscrepancy) {
            approvalService.recordPending(ApprovalType.PURCHASE_RATE_VARIANCE, "PurchaseInvoice", saved.getId(),
                    "Invoice rate differs from GRN rate on " + saved.getInvoiceNo());
        }

        ProcurementDtos.PurchaseInvoiceDto dto = toInvoiceDto(saved);
        auditService.record("PurchaseInvoice", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Posted purchase invoice " + saved.getInvoiceNo());
        return dto;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProcurementDtos.PurchaseReturnDto> listReturns(Pageable pageable) {
        return PageResponse.from(returnRepository.findAll(pageable).map(PurchaseInvoiceService::toReturnDto));
    }

    @Transactional
    public ProcurementDtos.PurchaseReturnDto createReturn(ProcurementDtos.PurchaseReturnRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Farmer vendor = vendorRepository.findById(request.vendorId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Vendor not found"));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));
        PurchaseInvoice invoice = request.purchaseInvoiceId() != null
                ? invoiceRepository.findById(request.purchaseInvoiceId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Purchase invoice not found"))
                : null;

        PurchaseReturn pr = new PurchaseReturn();
        pr.setReturnNo("PRT-" + request.returnDate().getYear() + "-"
                + String.format("%05d", returnRepository.countByTenantId(tenantId) + 1));
        pr.setReturnDate(request.returnDate());
        pr.setVendor(vendor);
        pr.setPurchaseInvoice(invoice);
        pr.setWarehouse(warehouse);
        pr.setReason(request.reason().trim());

        BigDecimal totalTaxable = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal totalTax = ScaleConstants.money(BigDecimal.ZERO);
        ItemType primaryType = ItemType.RAW_MATERIAL;

        for (ProcurementDtos.PurchaseReturnLineRequest lr : request.lines()) {
            StockBatch batch = batchRepository.findById(lr.batchId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Stock batch not found"));
            primaryType = batch.getItemType();
            BigDecimal qty = ScaleConstants.weight(lr.quantity());
            BigDecimal rate = ScaleConstants.money(lr.unitRate());
            BigDecimal taxAmt = ScaleConstants.money(lr.taxAmount());
            BigDecimal taxable = ScaleConstants.money(qty.multiply(rate));
            BigDecimal lineTotal = taxable.add(taxAmt);

            PurchaseReturnLine line = new PurchaseReturnLine();
            line.setTenantId(tenantId);
            line.setPurchaseReturn(pr);
            line.setBatch(batch);
            line.setSku(batch.getSku());
            line.setQuantity(qty);
            line.setUnitRate(rate);
            line.setTaxAmount(taxAmt);
            line.setLineTotal(lineTotal);
            pr.getLines().add(line);

            totalTaxable = totalTaxable.add(taxable);
            totalTax = totalTax.add(taxAmt);
        }

        BigDecimal totalAmount = totalTaxable.add(totalTax);
        pr.setTotalAmount(totalAmount);
        PurchaseReturn saved = returnRepository.save(pr);

        for (PurchaseReturnLine line : saved.getLines()) {
            inventoryService.consumeSpecificBatch(
                    line.getBatch().getId(),
                    line.getQuantity(),
                    saved.getReturnDate(),
                    StockTxType.PURCHASE_RETURN,
                    "PurchaseReturn",
                    saved.getId(),
                    "Purchase return " + saved.getReturnNo()
            );
        }

        var vendorPayableAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.VENDOR_PAYABLE);
        var invAcc = accountingSeedService.requireSystemAccount(inventoryService.inventoryRoleFor(primaryType));
        List<AccountingDtos.JournalLineCommand> jLines = new ArrayList<>();
        jLines.add(new AccountingDtos.JournalLineCommand(
                vendorPayableAcc.getId(), "VENDOR", vendor.getId(), totalAmount, BigDecimal.ZERO,
                "Debit note " + saved.getReturnNo()));
        jLines.add(new AccountingDtos.JournalLineCommand(
                invAcc.getId(), null, null, BigDecimal.ZERO, totalTaxable,
                "Stock returned " + saved.getReturnNo()));
        if (totalTax.compareTo(BigDecimal.ZERO) > 0) {
            var inputGstAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.INPUT_GST);
            jLines.add(new AccountingDtos.JournalLineCommand(
                    inputGstAcc.getId(), null, null, BigDecimal.ZERO, totalTax,
                    "Input GST reversed on " + saved.getReturnNo()));
        }
        JournalEntry je = accountingService.postJournal(
                saved.getReturnDate(), "PURCHASE_RETURN", saved.getId(),
                "Purchase Return " + saved.getReturnNo(), jLines);
        saved.setJournalEntryId(je.getId());
        saved = returnRepository.save(saved);

        ProcurementDtos.PurchaseReturnDto dto = toReturnDto(saved);
        auditService.record("PurchaseReturn", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Posted purchase return " + saved.getReturnNo());
        return dto;
    }

    @Transactional(readOnly = true)
    public ProcurementDtos.ProcurementDiscrepancyResponse getDiscrepancies() {
        List<ProcurementDtos.PoPendingReceiptDto> pendingReceipts = new ArrayList<>();
        for (PurchaseOrder po : poRepository.findOrdersWithPendingReceipts()) {
            po.getLines().stream()
                    .filter(l -> l.getReceivedQty().compareTo(l.getOrderedQty()) < 0)
                    .forEach(l -> pendingReceipts.add(new ProcurementDtos.PoPendingReceiptDto(
                            po.getId(), po.getPoNo(), po.getPoDate(), po.getVendor().getName(),
                            l.getSku().getCode(), l.getOrderedQty(), l.getReceivedQty(),
                            l.getOrderedQty().subtract(l.getReceivedQty()))));
        }

        List<ProcurementDtos.GrnPendingInvoiceDto> pendingInvoices = new ArrayList<>();
        for (GoodsReceipt grn : grnRepository.findGrnsWithPendingInvoicing()) {
            grn.getLines().stream()
                    .filter(l -> l.getInvoicedQty().compareTo(l.getAcceptedQty()) < 0)
                    .forEach(l -> pendingInvoices.add(new ProcurementDtos.GrnPendingInvoiceDto(
                            grn.getId(), grn.getGrnNo(), grn.getReceiptDate(), grn.getVendor().getName(),
                            l.getSku().getCode(), l.getAcceptedQty(), l.getInvoicedQty(),
                            l.getAcceptedQty().subtract(l.getInvoicedQty()))));
        }

        List<ProcurementDtos.PurchaseInvoiceDto> rateVariances = invoiceRepository.findAll().stream()
                .filter(PurchaseInvoice::isHasRateDiscrepancy)
                .map(PurchaseInvoiceService::toInvoiceDto)
                .toList();

        return new ProcurementDtos.ProcurementDiscrepancyResponse(pendingReceipts, pendingInvoices, rateVariances);
    }

    public static ProcurementDtos.PurchaseInvoiceDto toInvoiceDto(PurchaseInvoice inv) {
        var lines = inv.getLines().stream()
                .map(l -> new ProcurementDtos.PurchaseInvoiceLineDto(
                        l.getId(),
                        l.getGrnLine() != null ? l.getGrnLine().getId() : null,
                        l.getSku().getId(), l.getSku().getCode(), l.getSku().getName(),
                        l.getQuantity(), l.getRate(), l.getTaxableAmount(),
                        l.getTaxRate().getId(), l.getTaxRate().getCode(),
                        l.getCgstAmount(), l.getSgstAmount(), l.getIgstAmount(), l.getLineTotal()))
                .toList();
        return new ProcurementDtos.PurchaseInvoiceDto(
                inv.getId(), inv.getInvoiceNo(), inv.getVendorInvoiceNo(),
                inv.getInvoiceDate(), inv.getDueDate(),
                inv.getVendor().getId(), inv.getVendor().getCode(), inv.getVendor().getName(),
                inv.getPurchaseOrder() != null ? inv.getPurchaseOrder().getId() : null,
                inv.getGoodsReceipt() != null ? inv.getGoodsReceipt().getId() : null,
                inv.isInterState(), inv.getTaxableAmount(),
                inv.getCgstAmount(), inv.getSgstAmount(), inv.getIgstAmount(),
                inv.getFreightAmount(), inv.getOtherCharges(),
                inv.getTotalAmount(), inv.getPaidAmount(),
                inv.getTotalAmount().subtract(inv.getPaidAmount()),
                inv.getStatus(), inv.isHasRateDiscrepancy(), inv.getJournalEntryId(), lines);
    }

    public static ProcurementDtos.PurchaseReturnDto toReturnDto(PurchaseReturn pr) {
        return new ProcurementDtos.PurchaseReturnDto(
                pr.getId(), pr.getReturnNo(), pr.getReturnDate(),
                pr.getVendor().getId(), pr.getVendor().getName(),
                pr.getPurchaseInvoice() != null ? pr.getPurchaseInvoice().getId() : null,
                pr.getWarehouse().getId(), pr.getWarehouse().getCode(),
                pr.getTotalAmount(), pr.getReason(), pr.getJournalEntryId());
    }
}
