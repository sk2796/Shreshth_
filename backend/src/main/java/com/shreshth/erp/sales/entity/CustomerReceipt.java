package com.shreshth.erp.sales.entity;

import com.shreshth.erp.accounting.LedgerAccount;
import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Customer;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "customer_receipts")
public class CustomerReceipt extends BaseTenantEntity {

    @Column(name = "receipt_no", nullable = false, length = 40)
    private String receiptNo;

    @Column(name = "receipt_date", nullable = false)
    private LocalDate receiptDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "payment_mode", nullable = false, length = 20)
    private String paymentMode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bank_account_id")
    private LedgerAccount bankAccount;

    @Column(name = "reference_no", length = 80)
    private String referenceNo;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "unallocated_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal unallocatedAmount = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    @Column(name = "remarks", length = 300)
    private String remarks;

    @OneToMany(mappedBy = "receipt", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CustomerReceiptAllocation> allocations = new ArrayList<>();

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public void setReceiptDate(LocalDate receiptDate) { this.receiptDate = receiptDate; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public String getPaymentMode() { return paymentMode; }
    public void setPaymentMode(String paymentMode) { this.paymentMode = paymentMode; }
    public LedgerAccount getBankAccount() { return bankAccount; }
    public void setBankAccount(LedgerAccount bankAccount) { this.bankAccount = bankAccount; }
    public String getReferenceNo() { return referenceNo; }
    public void setReferenceNo(String referenceNo) { this.referenceNo = referenceNo; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = ScaleConstants.money(amount); }
    public BigDecimal getUnallocatedAmount() { return unallocatedAmount; }
    public void setUnallocatedAmount(BigDecimal unallocatedAmount) { this.unallocatedAmount = ScaleConstants.money(unallocatedAmount); }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<CustomerReceiptAllocation> getAllocations() { return allocations; }
    public void setAllocations(List<CustomerReceiptAllocation> allocations) { this.allocations = allocations; }
}
