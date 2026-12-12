package com.shreshth.erp.procurement.entity;

import com.shreshth.erp.accounting.LedgerAccount;
import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Farmer;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "vendor_payments")
public class VendorPayment extends BaseTenantEntity {

    @Column(name = "payment_no", nullable = false, length = 40)
    private String paymentNo;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Farmer vendor;

    @Column(name = "payment_mode", nullable = false, length = 20)
    private String paymentMode;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bank_account_id", nullable = false)
    private LedgerAccount bankAccount;

    @Column(name = "reference_no", length = 80)
    private String referenceNo;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "unallocated_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal unallocatedAmount = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "remarks", length = 300)
    private String remarks;

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<VendorPaymentAllocation> allocations = new ArrayList<>();

    public String getPaymentNo() { return paymentNo; }
    public void setPaymentNo(String paymentNo) { this.paymentNo = paymentNo; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public Farmer getVendor() { return vendor; }
    public void setVendor(Farmer vendor) { this.vendor = vendor; }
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
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public List<VendorPaymentAllocation> getAllocations() { return allocations; }
    public void setAllocations(List<VendorPaymentAllocation> allocations) { this.allocations = allocations; }
}
