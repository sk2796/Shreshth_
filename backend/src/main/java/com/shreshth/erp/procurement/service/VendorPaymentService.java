package com.shreshth.erp.procurement.service;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.accounting.AccountingSeedService;
import com.shreshth.erp.accounting.AccountingService;
import com.shreshth.erp.accounting.JournalEntry;
import com.shreshth.erp.accounting.LedgerAccount;
import com.shreshth.erp.accounting.LedgerAccountRepository;
import com.shreshth.erp.accounting.SystemAccountRole;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.entity.PurchaseInvoice;
import com.shreshth.erp.procurement.entity.PurchaseReturn;
import com.shreshth.erp.procurement.entity.VendorPayment;
import com.shreshth.erp.procurement.entity.VendorPaymentAllocation;
import com.shreshth.erp.procurement.repository.PurchaseInvoiceRepository;
import com.shreshth.erp.procurement.repository.PurchaseReturnRepository;
import com.shreshth.erp.procurement.repository.VendorPaymentRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class VendorPaymentService {

    private final VendorPaymentRepository paymentRepository;
    private final PurchaseInvoiceRepository invoiceRepository;
    private final PurchaseReturnRepository returnRepository;
    private final FarmerRepository vendorRepository;
    private final LedgerAccountRepository accountRepository;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final AuditService auditService;

    public VendorPaymentService(
            VendorPaymentRepository paymentRepository,
            PurchaseInvoiceRepository invoiceRepository,
            PurchaseReturnRepository returnRepository,
            FarmerRepository vendorRepository,
            LedgerAccountRepository accountRepository,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            AuditService auditService
    ) {
        this.paymentRepository = paymentRepository;
        this.invoiceRepository = invoiceRepository;
        this.returnRepository = returnRepository;
        this.vendorRepository = vendorRepository;
        this.accountRepository = accountRepository;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProcurementDtos.VendorPaymentDto> list(Pageable pageable) {
        return PageResponse.from(paymentRepository.findAll(pageable).map(VendorPaymentService::toDto));
    }

    @Transactional
    public ProcurementDtos.VendorPaymentDto recordPayment(ProcurementDtos.VendorPaymentRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Farmer vendor = vendorRepository.findById(request.vendorId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Vendor not found"));

        LedgerAccount bankAccount = request.bankAccountId() != null
                ? accountRepository.findById(request.bankAccountId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Bank/Cash account not found"))
                : accountingSeedService.requireSystemAccount(
                        "CASH".equalsIgnoreCase(request.paymentMode())
                                ? SystemAccountRole.CASH
                                : SystemAccountRole.BANK);

        BigDecimal paymentAmount = ScaleConstants.money(request.amount());
        BigDecimal allocatedSum = ScaleConstants.money(BigDecimal.ZERO);

        VendorPayment payment = new VendorPayment();
        payment.setPaymentNo("VPAY-" + request.paymentDate().getYear() + "-"
                + String.format("%05d", paymentRepository.countByTenantId(tenantId) + 1));
        payment.setPaymentDate(request.paymentDate());
        payment.setVendor(vendor);
        payment.setPaymentMode(request.paymentMode().trim().toUpperCase());
        payment.setBankAccount(bankAccount);
        payment.setReferenceNo(request.referenceNo());
        payment.setAmount(paymentAmount);
        payment.setRemarks(request.remarks());

        if (request.allocations() != null) {
            for (ProcurementDtos.PaymentAllocationRequest ar : request.allocations()) {
                PurchaseInvoice invoice = invoiceRepository.findById(ar.purchaseInvoiceId())
                        .orElseThrow(() -> new DomainException.ResourceNotFoundException("Purchase invoice not found"));
                if (!invoice.getVendor().getId().equals(vendor.getId())) {
                    throw new DomainException.BusinessRuleViolationException("Invoice does not belong to selected vendor");
                }
                BigDecimal allocAmt = ScaleConstants.money(ar.allocatedAmount());
                BigDecimal outstanding = invoice.getTotalAmount().subtract(invoice.getPaidAmount());
                if (allocAmt.compareTo(outstanding) > 0) {
                    throw new DomainException.BusinessRuleViolationException(
                            "Allocated amount exceeds invoice outstanding balance (" + outstanding + ")");
                }
                invoice.setPaidAmount(invoice.getPaidAmount().add(allocAmt));
                invoice.setStatus(invoice.getPaidAmount().compareTo(invoice.getTotalAmount()) >= 0
                        ? "PAID" : "PARTIALLY_PAID");
                invoiceRepository.save(invoice);

                VendorPaymentAllocation alloc = new VendorPaymentAllocation();
                alloc.setTenantId(tenantId);
                alloc.setPayment(payment);
                alloc.setPurchaseInvoice(invoice);
                alloc.setAllocatedAmount(allocAmt);
                payment.getAllocations().add(alloc);
                allocatedSum = allocatedSum.add(allocAmt);
            }
        }

        if (allocatedSum.compareTo(paymentAmount) > 0) {
            throw new DomainException.BusinessRuleViolationException("Total allocated amount exceeds payment amount");
        }
        payment.setUnallocatedAmount(paymentAmount.subtract(allocatedSum));

        VendorPayment saved = paymentRepository.save(payment);

        var vendorPayableAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.VENDOR_PAYABLE);
        JournalEntry je = accountingService.postJournal(
                saved.getPaymentDate(),
                "VENDOR_PAYMENT",
                saved.getId(),
                "Payment " + saved.getPaymentNo() + " to " + vendor.getName(),
                List.of(
                        new AccountingDtos.JournalLineCommand(vendorPayableAcc.getId(), "VENDOR", vendor.getId(),
                                paymentAmount, BigDecimal.ZERO, "Vendor payment " + saved.getPaymentNo()),
                        new AccountingDtos.JournalLineCommand(bankAccount.getId(), null, null,
                                BigDecimal.ZERO, paymentAmount, "Paid via " + saved.getPaymentMode())
                )
        );
        saved.setJournalEntryId(je.getId());
        saved = paymentRepository.save(saved);

        ProcurementDtos.VendorPaymentDto dto = toDto(saved);
        auditService.record("VendorPayment", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Recorded vendor payment " + saved.getPaymentNo());
        return dto;
    }

    @Transactional(readOnly = true)
    public ProcurementDtos.VendorLedgerResponse getVendorLedger(UUID vendorId) {
        Farmer vendor = vendorRepository.findById(vendorId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Vendor not found"));

        List<ProcurementDtos.VendorLedgerEntryDto> rawEntries = new ArrayList<>();
        BigDecimal totalBilled = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal totalReturns = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal totalPaid = ScaleConstants.money(BigDecimal.ZERO);

        for (PurchaseInvoice inv : invoiceRepository.findByVendorIdOrderByInvoiceDateAsc(vendorId)) {
            totalBilled = totalBilled.add(inv.getTotalAmount());
            rawEntries.add(new ProcurementDtos.VendorLedgerEntryDto(
                    inv.getInvoiceDate(), inv.getInvoiceNo(), "INVOICE",
                    inv.getTotalAmount(), BigDecimal.ZERO, BigDecimal.ZERO,
                    "Vendor Inv: " + inv.getVendorInvoiceNo()));
        }

        for (PurchaseReturn ret : returnRepository.findByVendorIdOrderByReturnDateAsc(vendorId)) {
            totalReturns = totalReturns.add(ret.getTotalAmount());
            rawEntries.add(new ProcurementDtos.VendorLedgerEntryDto(
                    ret.getReturnDate(), ret.getReturnNo(), "RETURN",
                    BigDecimal.ZERO, ret.getTotalAmount(), BigDecimal.ZERO,
                    ret.getReason()));
        }

        for (VendorPayment pay : paymentRepository.findByVendorIdOrderByPaymentDateAsc(vendorId)) {
            totalPaid = totalPaid.add(pay.getAmount());
            rawEntries.add(new ProcurementDtos.VendorLedgerEntryDto(
                    pay.getPaymentDate(), pay.getPaymentNo(), "PAYMENT",
                    BigDecimal.ZERO, pay.getAmount(), BigDecimal.ZERO,
                    pay.getPaymentMode() + (pay.getReferenceNo() != null ? " / " + pay.getReferenceNo() : "")));
        }

        rawEntries.sort(Comparator.comparing(ProcurementDtos.VendorLedgerEntryDto::date)
                .thenComparing(ProcurementDtos.VendorLedgerEntryDto::documentNo));

        BigDecimal running = ScaleConstants.money(vendor.getOpeningBalance());
        List<ProcurementDtos.VendorLedgerEntryDto> ledger = new ArrayList<>();
        for (ProcurementDtos.VendorLedgerEntryDto e : rawEntries) {
            running = running.add(e.creditAmount()).subtract(e.debitAmount());
            ledger.add(new ProcurementDtos.VendorLedgerEntryDto(
                    e.date(), e.documentNo(), e.type(), e.creditAmount(), e.debitAmount(), running, e.remarks()));
        }

        return new ProcurementDtos.VendorLedgerResponse(
                vendor.getId(), vendor.getCode(), vendor.getName(),
                vendor.getOpeningBalance(), totalBilled, totalReturns, totalPaid, running, ledger);
    }

    private static ProcurementDtos.VendorPaymentDto toDto(VendorPayment p) {
        return new ProcurementDtos.VendorPaymentDto(
                p.getId(), p.getPaymentNo(), p.getPaymentDate(),
                p.getVendor().getId(), p.getVendor().getCode(), p.getVendor().getName(),
                p.getPaymentMode(), p.getBankAccount().getId(), p.getBankAccount().getName(),
                p.getReferenceNo(), p.getAmount(), p.getUnallocatedAmount(),
                p.getRemarks(), p.getJournalEntryId());
    }
}
