package com.shreshth.erp.accounting;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "journal_lines")
public class JournalLine extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_entry_id", nullable = false)
    private JournalEntry journalEntry;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private LedgerAccount account;

    @Column(name = "party_type", length = 30)
    private String partyType;

    @Column(name = "party_id")
    private UUID partyId;

    @Column(name = "debit", nullable = false, precision = 15, scale = 2)
    private BigDecimal debit = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "credit", nullable = false, precision = 15, scale = 2)
    private BigDecimal credit = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "narration", length = 250)
    private String narration;

    public JournalEntry getJournalEntry() { return journalEntry; }
    public void setJournalEntry(JournalEntry journalEntry) { this.journalEntry = journalEntry; }
    public LedgerAccount getAccount() { return account; }
    public void setAccount(LedgerAccount account) { this.account = account; }
    public String getPartyType() { return partyType; }
    public void setPartyType(String partyType) { this.partyType = partyType; }
    public UUID getPartyId() { return partyId; }
    public void setPartyId(UUID partyId) { this.partyId = partyId; }
    public BigDecimal getDebit() { return debit; }
    public void setDebit(BigDecimal debit) { this.debit = ScaleConstants.money(debit); }
    public BigDecimal getCredit() { return credit; }
    public void setCredit(BigDecimal credit) { this.credit = ScaleConstants.money(credit); }
    public String getNarration() { return narration; }
    public void setNarration(String narration) { this.narration = narration; }
}
