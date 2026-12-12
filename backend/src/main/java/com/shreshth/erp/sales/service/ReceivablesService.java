package com.shreshth.erp.sales.service;

import com.shreshth.erp.accounting.*;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.QualityStatus;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.masters.entity.Customer;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.TaxRate;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.repository.CustomerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.TaxRateRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.sales.dto.SalesDtos;
import com.shreshth.erp.sales.entity.*;
import com.shreshth.erp.sales.repository.CustomerReceiptRepository;
import com.shreshth.erp.sales.repository.SalesCreditNoteRepository;
import com.shreshth.erp.sales.repository.SalesInvoiceRepository;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantContext;
import com.shreshth.erp.tenant.TenantRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ReceivablesService {

    private final SalesCreditNoteRepository creditNoteRepository;
    private final CustomerReceiptRepository receiptRepository;
    private final SalesInvoiceRepository invoiceRepository;
    private final CustomerRepository customerRepository;
    private final SkuRepository skuRepository;
    private final WarehouseRepository warehouseRepository;
    private final TaxRateRepository taxRateRepository;
    private final TenantRepository tenantRepository;
    private final LedgerAccountRepository accountRepository;
    private final InventoryService inventoryService;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final AuditService auditService;

    public ReceivablesService(
            SalesCreditNoteRepository creditNoteRepository,
            CustomerReceiptRepository receiptRepository,
            SalesInvoiceRepository invoiceRepository,
            CustomerRepository customerRepository,
            SkuRepository skuRepository,
            WarehouseRepository warehouseRepository,
            TaxRateRepository taxRateRepository,
            TenantRepository tenantRepository,
            LedgerAccountRepository accountRepository,
            InventoryService inventoryService,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            AuditService auditService
    ) {
        this.creditNoteRepository = creditNoteRepository;
        this.receiptRepository = receiptRepository;
        this.invoiceRepository = invoiceRepository;
        this.customerRepository = customerRepository;
        this.skuRepository = skuRepository;
        this.warehouseRepository = warehouseRepository;
        this.taxRateRepository = taxRateRepository;
        this.tenantRepository = tenantRepository;
        this.accountRepository = accountRepository;
        this.inventoryService = inventoryService;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SalesDtos.CreditNoteDto> listCreditNotes(Pageable pageable) {
        return PageResponse.from(creditNoteRepository.findAll(pageable).map(ReceivablesService::toCreditNoteDto));
    }

    @Transactional(readOnly = true)
    public PageResponse<SalesDtos.CustomerReceiptDto> listReceipts(Pageable pageable) {
        return PageResponse.from(receiptRepository.findAll(pageable).map(ReceivablesService::toReceiptDto));
    }

    @Transactional
    public SalesDtos.CreditNoteDto createCreditNote(SalesDtos.CreateCreditNoteRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
        SalesInvoice invoice = request.salesInvoiceId() != null
                ? invoiceRepository.findById(request.salesInvoiceId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Sales invoice not found"))
                : null;
        if (invoice != null && !invoice.getCustomer().getId().equals(customer.getId())) {
            throw new DomainException.BusinessRuleViolationException("Sales invoice does not belong to selected customer");
        }

        boolean interState = invoice != null
                ? invoice.isInterState()
                : GstCalculator.isInterState(tenant.getStateCode(), customer.getStateCode());

        SalesCreditNote cn = new SalesCreditNote();
        cn.setCreditNoteNo("CN-" + request.noteDate().getYear() + "-"
                + String.format("%05d", creditNoteRepository.countByTenantId(tenantId) + 1));
        cn.setNoteDate(request.noteDate());
        cn.setCustomer(customer);
        cn.setSalesInvoice(invoice);
        cn.setReason(request.reason().trim());

        BigDecimal taxableTotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal cgstTotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal sgstTotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal igstTotal = ScaleConstants.money(BigDecimal.ZERO);

        for (SalesDtos.CreditNoteLineRequest lr : request.lines()) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found"));
            TaxRate taxRate = lr.taxRateId() != null
                    ? taxRateRepository.findById(lr.taxRateId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tax rate not found"))
                    : sku.getProduct().getTaxRate();
            if (taxRate == null) {
                throw new DomainException.BusinessRuleViolationException("Tax rate missing for SKU " + sku.getCode());
            }
            String condition = lr.conditionStatus().trim().toUpperCase();
            if (!"GOOD".equals(condition) && !"DAMAGED".equals(condition)) {
                throw new DomainException.BusinessRuleViolationException("Return conditionStatus must be GOOD or DAMAGED");
            }
            Warehouse wh = lr.warehouseId() != null
                    ? warehouseRepository.findById(lr.warehouseId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"))
                    : null;
            if ("GOOD".equals(condition) && wh == null) {
                throw new DomainException.BusinessRuleViolationException("Warehouse is required for GOOD stock return");
            }

            var res = GstCalculator.computeLine(lr.packs(), lr.unitRate(), BigDecimal.ZERO, taxRate, interState);
            BigDecimal weightKg = ScaleConstants.weight(sku.getPackWeightKg().multiply(BigDecimal.valueOf(lr.packs())));

            SalesCreditNoteLine line = new SalesCreditNoteLine();
            line.setTenantId(tenantId);
            line.setCreditNote(cn);
            line.setSku(sku);
            line.setWarehouse(wh);
            line.setConditionStatus(condition);
            line.setPacks(lr.packs());
            line.setWeightKg(weightKg);
            line.setUnitRate(lr.unitRate());
            line.setTaxableAmount(res.taxableAmount());
            line.setTaxRate(taxRate);
            line.setCgstAmount(res.cgstAmount());
            line.setSgstAmount(res.sgstAmount());
            line.setIgstAmount(res.igstAmount());
            line.setLineTotal(res.lineTotal());
            cn.getLines().add(line);

            taxableTotal = taxableTotal.add(res.taxableAmount());
            cgstTotal = cgstTotal.add(res.cgstAmount());
            sgstTotal = sgstTotal.add(res.sgstAmount());
            igstTotal = igstTotal.add(res.igstAmount());

            if (wh != null) {
                inventoryService.receiveBatch(
                        cn.getCreditNoteNo() + "-RET",
                        sku,
                        wh,
                        null,
                        "SalesCreditNote",
                        cn.getId(),
                        request.noteDate(),
                        request.noteDate(),
                        sku.getShelfLifeDays() != null ? request.noteDate().plusDays(sku.getShelfLifeDays()) : null,
                        weightKg,
                        lr.packs(),
                        ScaleConstants.money(BigDecimal.ZERO),
                        null,
                        "GOOD".equals(condition) ? QualityStatus.RELEASED : QualityStatus.REJECTED,
                        StockTxType.SALES_RETURN,
                        "Sales return (" + condition + ") from " + customer.getName()
                );
            }
        }

        BigDecimal total = ScaleConstants.money(taxableTotal.add(cgstTotal).add(sgstTotal).add(igstTotal));
        cn.setTaxableAmount(taxableTotal);
        cn.setCgstAmount(cgstTotal);
        cn.setSgstAmount(sgstTotal);
        cn.setIgstAmount(igstTotal);
        cn.setTotalAmount(total);

        SalesCreditNote saved = creditNoteRepository.saveAndFlush(cn);

        var arAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.CUSTOMER_RECEIVABLE);
        var revAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.SALES_REVENUE);
        var outGstAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.OUTPUT_GST);
        BigDecimal totalGst = ScaleConstants.money(cgstTotal.add(sgstTotal).add(igstTotal));

        List<AccountingDtos.JournalLineCommand> jLines = new ArrayList<>();
        jLines.add(new AccountingDtos.JournalLineCommand(revAcc.getId(), null, null,
                taxableTotal, BigDecimal.ZERO, "Sales return revenue reversal " + saved.getCreditNoteNo()));
        if (totalGst.compareTo(BigDecimal.ZERO) > 0) {
            jLines.add(new AccountingDtos.JournalLineCommand(outGstAcc.getId(), null, null,
                    totalGst, BigDecimal.ZERO, "Output GST reversal " + saved.getCreditNoteNo()));
        }
        jLines.add(new AccountingDtos.JournalLineCommand(arAcc.getId(), "CUSTOMER", customer.getId(),
                BigDecimal.ZERO, total, "Credit note " + saved.getCreditNoteNo()));

        JournalEntry je = accountingService.postJournal(
                request.noteDate(), "SALES_CREDIT_NOTE", saved.getId(),
                "Credit Note " + saved.getCreditNoteNo() + " (" + customer.getName() + ")", jLines);
        saved.setJournalEntryId(je.getId());
        saved = creditNoteRepository.saveAndFlush(saved);

        if (invoice != null) {
            invoice.setCreditedAmount(invoice.getCreditedAmount().add(total));
            BigDecimal remaining = invoice.getTotalAmount().subtract(invoice.getPaidAmount()).subtract(invoice.getCreditedAmount());
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                invoice.setStatus("SETTLED");
            }
            invoiceRepository.save(invoice);
        }

        SalesDtos.CreditNoteDto dto = toCreditNoteDto(saved);
        auditService.record("SalesCreditNote", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Issued sales credit note " + saved.getCreditNoteNo() + " amount=" + total);
        return dto;
    }

    @Transactional
    public SalesDtos.CustomerReceiptDto recordReceipt(SalesDtos.CustomerReceiptRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
        LedgerAccount bankAccount = request.bankAccountId() != null
                ? accountRepository.findById(request.bankAccountId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Bank/Cash account not found"))
                : accountingSeedService.requireSystemAccount(
                        "CASH".equalsIgnoreCase(request.paymentMode())
                                ? SystemAccountRole.CASH
                                : SystemAccountRole.BANK);

        BigDecimal receiptAmt = ScaleConstants.money(request.amount());
        BigDecimal allocatedSum = ScaleConstants.money(BigDecimal.ZERO);

        CustomerReceipt receipt = new CustomerReceipt();
        receipt.setReceiptNo("RCPT-" + request.receiptDate().getYear() + "-"
                + String.format("%05d", receiptRepository.countByTenantId(tenantId) + 1));
        receipt.setReceiptDate(request.receiptDate());
        receipt.setCustomer(customer);
        receipt.setPaymentMode(request.paymentMode().trim().toUpperCase());
        receipt.setBankAccount(bankAccount);
        receipt.setReferenceNo(request.referenceNo());
        receipt.setAmount(receiptAmt);
        receipt.setRemarks(request.remarks());

        if (request.allocations() != null && !request.allocations().isEmpty()) {
            for (SalesDtos.ReceiptAllocationRequest ar : request.allocations()) {
                SalesInvoice inv = invoiceRepository.findById(ar.salesInvoiceId())
                        .orElseThrow(() -> new DomainException.ResourceNotFoundException("Sales invoice not found"));
                if (!inv.getCustomer().getId().equals(customer.getId())) {
                    throw new DomainException.BusinessRuleViolationException("Invoice does not belong to selected customer");
                }
                BigDecimal allocAmt = ScaleConstants.money(ar.allocatedAmount());
                BigDecimal outstanding = invoiceOutstanding(inv);
                if (allocAmt.compareTo(outstanding) > 0) {
                    throw new DomainException.BusinessRuleViolationException(
                            "Allocated amount exceeds invoice " + inv.getInvoiceNo() + " balance " + outstanding);
                }
                applyAllocation(tenantId, receipt, inv, allocAmt);
                allocatedSum = allocatedSum.add(allocAmt);
            }
        } else if (request.autoAllocateFifo()) {
            BigDecimal remainingToAllocate = receiptAmt;
            for (SalesInvoice inv : invoiceRepository.findByCustomerIdOrderByInvoiceDateAsc(customer.getId())) {
                if (remainingToAllocate.compareTo(BigDecimal.ZERO) <= 0) break;
                BigDecimal outstanding = invoiceOutstanding(inv);
                if (outstanding.compareTo(BigDecimal.ZERO) <= 0) continue;
                BigDecimal take = remainingToAllocate.min(outstanding);
                applyAllocation(tenantId, receipt, inv, take);
                allocatedSum = allocatedSum.add(take);
                remainingToAllocate = remainingToAllocate.subtract(take);
            }
        }

        if (allocatedSum.compareTo(receiptAmt) > 0) {
            throw new DomainException.BusinessRuleViolationException("Total allocated exceeds receipt amount");
        }
        receipt.setUnallocatedAmount(receiptAmt.subtract(allocatedSum));

        CustomerReceipt saved = receiptRepository.saveAndFlush(receipt);

        var arAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.CUSTOMER_RECEIVABLE);
        JournalEntry je = accountingService.postJournal(
                request.receiptDate(),
                "CUSTOMER_RECEIPT",
                saved.getId(),
                "Customer receipt " + saved.getReceiptNo() + " (" + customer.getName() + ")",
                List.of(
                        new AccountingDtos.JournalLineCommand(bankAccount.getId(), null, null,
                                receiptAmt, BigDecimal.ZERO, "Collection via " + saved.getPaymentMode()),
                        new AccountingDtos.JournalLineCommand(arAcc.getId(), "CUSTOMER", customer.getId(),
                                BigDecimal.ZERO, receiptAmt, "Receivable settled " + saved.getReceiptNo())
                )
        );
        saved.setJournalEntryId(je.getId());
        saved = receiptRepository.saveAndFlush(saved);

        SalesDtos.CustomerReceiptDto dto = toReceiptDto(saved);
        auditService.record("CustomerReceipt", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Recorded customer receipt " + saved.getReceiptNo() + " amount=" + receiptAmt);
        return dto;
    }

    @Transactional(readOnly = true)
    public SalesDtos.CustomerLedgerDto getCustomerLedger(UUID customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
        List<SalesInvoice> invoices = invoiceRepository.findByCustomerIdOrderByInvoiceDateAsc(customerId);
        List<SalesCreditNote> notes = creditNoteRepository.findByCustomerIdOrderByNoteDateAsc(customerId);
        List<CustomerReceipt> receipts = receiptRepository.findByCustomerIdOrderByReceiptDateAsc(customerId);

        record RawEntry(LocalDate date, String type, String docNo, String desc, BigDecimal dr, BigDecimal cr) {}
        List<RawEntry> raw = new ArrayList<>();
        if (customer.getOpeningBalance().compareTo(BigDecimal.ZERO) > 0) {
            raw.add(new RawEntry(LocalDate.of(2026, 1, 1), "OPENING", "-", "Opening receivable balance",
                    customer.getOpeningBalance(), BigDecimal.ZERO));
        }
        for (SalesInvoice i : invoices) {
            raw.add(new RawEntry(i.getInvoiceDate(), "INVOICE", i.getInvoiceNo(),
                    "GST Sales Invoice (Due " + i.getDueDate() + ")", i.getTotalAmount(), BigDecimal.ZERO));
        }
        for (SalesCreditNote c : notes) {
            raw.add(new RawEntry(c.getNoteDate(), "CREDIT_NOTE", c.getCreditNoteNo(),
                    c.getReason(), BigDecimal.ZERO, c.getTotalAmount()));
        }
        for (CustomerReceipt r : receipts) {
            raw.add(new RawEntry(r.getReceiptDate(), "RECEIPT", r.getReceiptNo(),
                    r.getPaymentMode() + (r.getReferenceNo() != null ? " (" + r.getReferenceNo() + ")" : ""),
                    BigDecimal.ZERO, r.getAmount()));
        }
        raw.sort(Comparator.comparing(RawEntry::date));

        BigDecimal running = ScaleConstants.money(BigDecimal.ZERO);
        List<SalesDtos.CustomerLedgerRow> rows = new ArrayList<>();
        for (RawEntry e : raw) {
            running = ScaleConstants.money(running.add(e.dr()).subtract(e.cr()));
            rows.add(new SalesDtos.CustomerLedgerRow(e.date(), e.type(), e.docNo(), e.desc(), e.dr(), e.cr(), running));
        }

        BigDecimal totalInvoiced = invoices.stream().map(SalesInvoice::getTotalAmount)
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);
        BigDecimal totalCredited = notes.stream().map(SalesCreditNote::getTotalAmount)
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);
        BigDecimal totalReceived = receipts.stream().map(CustomerReceipt::getAmount)
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);

        return new SalesDtos.CustomerLedgerDto(
                customer.getId(), customer.getCode(), customer.getName(), customer.getCreditLimit(),
                customer.getOpeningBalance(), totalInvoiced, totalCredited, totalReceived, running, rows);
    }

    @Transactional(readOnly = true)
    public List<SalesDtos.AgeingBucketRow> getReceivablesAgeing() {
        LocalDate today = LocalDate.now();
        record Acc(Customer customer, BigDecimal notDue, BigDecimal d30, BigDecimal d60, BigDecimal d90, BigDecimal over90) {}
        Map<UUID, Acc> map = new LinkedHashMap<>();

        for (SalesInvoice inv : invoiceRepository.findAll()) {
            BigDecimal due = invoiceOutstanding(inv);
            if (due.compareTo(BigDecimal.ZERO) <= 0) continue;
            long overdueDays = ChronoUnit.DAYS.between(inv.getDueDate(), today);
            Customer c = inv.getCustomer();
            map.compute(c.getId(), (_, cur) -> {
                Acc base = cur != null ? cur : new Acc(c,
                        ScaleConstants.money(BigDecimal.ZERO), ScaleConstants.money(BigDecimal.ZERO),
                        ScaleConstants.money(BigDecimal.ZERO), ScaleConstants.money(BigDecimal.ZERO),
                        ScaleConstants.money(BigDecimal.ZERO));
                if (overdueDays <= 0) return new Acc(c, base.notDue().add(due), base.d30(), base.d60(), base.d90(), base.over90());
                if (overdueDays <= 30) return new Acc(c, base.notDue(), base.d30().add(due), base.d60(), base.d90(), base.over90());
                if (overdueDays <= 60) return new Acc(c, base.notDue(), base.d30(), base.d60().add(due), base.d90(), base.over90());
                if (overdueDays <= 90) return new Acc(c, base.notDue(), base.d30(), base.d60(), base.d90().add(due), base.over90());
                return new Acc(c, base.notDue(), base.d30(), base.d60(), base.d90(), base.over90().add(due));
            });
        }

        return map.values().stream()
                .map(a -> {
                    BigDecimal total = ScaleConstants.money(
                            a.notDue().add(a.d30()).add(a.d60()).add(a.d90()).add(a.over90()));
                    return new SalesDtos.AgeingBucketRow(
                            a.customer().getId(), a.customer().getCode(), a.customer().getName(),
                            a.notDue(), a.d30(), a.d60(), a.d90(), a.over90(), total);
                })
                .toList();
    }

    private void applyAllocation(UUID tenantId, CustomerReceipt receipt, SalesInvoice inv, BigDecimal allocAmt) {
        CustomerReceiptAllocation alloc = new CustomerReceiptAllocation();
        alloc.setTenantId(tenantId);
        alloc.setReceipt(receipt);
        alloc.setSalesInvoice(inv);
        alloc.setAllocatedAmount(allocAmt);
        receipt.getAllocations().add(alloc);

        inv.setPaidAmount(inv.getPaidAmount().add(allocAmt));
        BigDecimal remaining = invoiceOutstanding(inv);
        inv.setStatus(remaining.compareTo(BigDecimal.ZERO) <= 0 ? "PAID" : "PARTIAL");
        invoiceRepository.save(inv);
    }

    private static BigDecimal invoiceOutstanding(SalesInvoice i) {
        return ScaleConstants.money(
                i.getTotalAmount().subtract(i.getPaidAmount()).subtract(i.getCreditedAmount()).max(BigDecimal.ZERO));
    }

    public static SalesDtos.CreditNoteDto toCreditNoteDto(SalesCreditNote c) {
        return new SalesDtos.CreditNoteDto(
                c.getId(), c.getCreditNoteNo(), c.getNoteDate(),
                c.getCustomer().getId(), c.getCustomer().getCode(), c.getCustomer().getName(),
                c.getSalesInvoice() != null ? c.getSalesInvoice().getId() : null,
                c.getSalesInvoice() != null ? c.getSalesInvoice().getInvoiceNo() : null,
                c.getReason(), c.getTaxableAmount(), c.getCgstAmount(), c.getSgstAmount(),
                c.getIgstAmount(), c.getTotalAmount());
    }

    public static SalesDtos.CustomerReceiptDto toReceiptDto(CustomerReceipt r) {
        return new SalesDtos.CustomerReceiptDto(
                r.getId(), r.getReceiptNo(), r.getReceiptDate(),
                r.getCustomer().getId(), r.getCustomer().getCode(), r.getCustomer().getName(),
                r.getPaymentMode(), r.getReferenceNo(), r.getAmount(), r.getUnallocatedAmount(), r.getRemarks());
    }
}
