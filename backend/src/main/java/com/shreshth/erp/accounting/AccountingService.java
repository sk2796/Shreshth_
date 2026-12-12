package com.shreshth.erp.accounting;

import com.shreshth.erp.approvals.ApprovalService;
import com.shreshth.erp.approvals.ApprovalType;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class AccountingService {

    private final LedgerAccountRepository accountRepository;
    private final JournalEntryRepository journalRepository;
    private final JournalLineRepository journalLineRepository;
    private final TaxTransactionRepository taxTransactionRepository;
    private final AccountingSeedService accountingSeedService;
    private final ApprovalService approvalService;
    private final AuditService auditService;

    public AccountingService(
            LedgerAccountRepository accountRepository,
            JournalEntryRepository journalRepository,
            JournalLineRepository journalLineRepository,
            TaxTransactionRepository taxTransactionRepository,
            AccountingSeedService accountingSeedService,
            ApprovalService approvalService,
            AuditService auditService
    ) {
        this.accountRepository = accountRepository;
        this.journalRepository = journalRepository;
        this.journalLineRepository = journalLineRepository;
        this.taxTransactionRepository = taxTransactionRepository;
        this.accountingSeedService = accountingSeedService;
        this.approvalService = approvalService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountingDtos.LedgerAccountDto> listAccounts(AccountType type, Pageable pageable) {
        Specification<LedgerAccount> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (type != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("accountType"), type));
        }
        return PageResponse.from(accountRepository.findAll(spec, pageable).map(AccountingService::toAccountDto));
    }

    @Transactional
    public AccountingDtos.LedgerAccountDto createAccount(AccountingDtos.CreateAccountRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (accountRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Account code already exists: " + code);
        }
        LedgerAccount acc = new LedgerAccount();
        acc.setCode(code);
        acc.setName(request.name().trim());
        acc.setAccountType(request.accountType());
        acc.setAccountGroup(request.accountGroup().trim());
        acc.setSystem(false);
        acc.setActive(true);
        LedgerAccount saved = accountRepository.save(acc);
        AccountingDtos.LedgerAccountDto dto = toAccountDto(saved);
        auditService.record("LedgerAccount", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created ledger account " + code);
        return dto;
    }

    @Transactional
    public JournalEntry postJournal(
            LocalDate entryDate,
            String sourceType,
            UUID sourceId,
            String description,
            List<AccountingDtos.JournalLineCommand> lineCommands
    ) {
        if (lineCommands == null || lineCommands.size() < 2) {
            throw new DomainException.BusinessRuleViolationException("Journal entry requires at least 2 lines");
        }
        UUID tenantId = TenantContext.getRequiredTenantId();
        accountingSeedService.ensureDefaultAccounts(tenantId);

        BigDecimal totalDebit = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal totalCredit = ScaleConstants.money(BigDecimal.ZERO);

        JournalEntry entry = new JournalEntry();
        entry.setTenantId(tenantId);
        entry.setEntryNo(nextEntryNo(tenantId, entryDate));
        entry.setEntryDate(entryDate);
        entry.setSourceType(sourceType);
        entry.setSourceId(sourceId);
        entry.setDescription(description);
        entry.setStatus("POSTED");

        for (AccountingDtos.JournalLineCommand cmd : lineCommands) {
            BigDecimal debit = ScaleConstants.money(cmd.debit() != null ? cmd.debit() : BigDecimal.ZERO);
            BigDecimal credit = ScaleConstants.money(cmd.credit() != null ? cmd.credit() : BigDecimal.ZERO);
            if (debit.compareTo(BigDecimal.ZERO) < 0 || credit.compareTo(BigDecimal.ZERO) < 0) {
                throw new DomainException.BusinessRuleViolationException("Debit and credit amounts must be non-negative");
            }
            if (debit.compareTo(BigDecimal.ZERO) == 0 && credit.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }
            LedgerAccount account = accountRepository.findById(cmd.accountId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Ledger account not found: " + cmd.accountId()));

            JournalLine line = new JournalLine();
            line.setTenantId(tenantId);
            line.setJournalEntry(entry);
            line.setAccount(account);
            line.setPartyType(cmd.partyType());
            line.setPartyId(cmd.partyId());
            line.setDebit(debit);
            line.setCredit(credit);
            line.setNarration(cmd.narration());
            entry.getLines().add(line);

            totalDebit = totalDebit.add(debit);
            totalCredit = totalCredit.add(credit);
        }

        if (totalDebit.compareTo(BigDecimal.ZERO) <= 0 || totalDebit.compareTo(totalCredit) != 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "Unbalanced journal entry: debit=" + totalDebit + ", credit=" + totalCredit);
        }

        entry.setTotalDebit(totalDebit);
        entry.setTotalCredit(totalCredit);
        JournalEntry saved = journalRepository.save(entry);
        auditService.record("JournalEntry", saved.getId().toString(), AuditAction.CREATE, null, toJournalDto(saved),
                "Posted journal " + saved.getEntryNo());
        return saved;
    }

    @Transactional
    public AccountingDtos.JournalEntryDto postManualJournal(AccountingDtos.ManualJournalRequest request) {
        List<AccountingDtos.JournalLineCommand> commands = request.lines().stream()
                .map(l -> new AccountingDtos.JournalLineCommand(
                        l.accountId(), null, null, l.debit(), l.credit(), l.narration()))
                .toList();
        JournalEntry saved = postJournal(request.entryDate(), "MANUAL_JOURNAL", null, request.description(), commands);
        approvalService.recordAutoApproved(ApprovalType.MANUAL_JOURNAL, "JournalEntry", saved.getId(),
                request.description(), "Posted by authorized finance user");
        return toJournalDto(saved);
    }

    @Transactional
    public AccountingDtos.JournalEntryDto reverseJournal(UUID journalId, AccountingDtos.ReverseJournalRequest request) {
        JournalEntry original = journalRepository.findById(journalId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Journal entry not found"));
        if ("REVERSED".equals(original.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("Journal entry is already reversed");
        }
        List<AccountingDtos.JournalLineCommand> reversedLines = original.getLines().stream()
                .map(l -> new AccountingDtos.JournalLineCommand(
                        l.getAccount().getId(),
                        l.getPartyType(),
                        l.getPartyId(),
                        l.getCredit(),
                        l.getDebit(),
                        "Reversal: " + request.reason()
                ))
                .toList();

        JournalEntry reversal = postJournal(
                request.reversalDate(),
                "REVERSAL",
                original.getId(),
                "Reversal of " + original.getEntryNo() + " (" + request.reason() + ")",
                reversedLines
        );
        reversal.setReversalOfId(original.getId());
        journalRepository.save(reversal);

        original.setStatus("REVERSED");
        journalRepository.save(original);
        auditService.record("JournalEntry", original.getId().toString(), AuditAction.STATUS_CHANGE,
                null, toJournalDto(reversal), "Reversed journal " + original.getEntryNo());
        return toJournalDto(reversal);
    }

    @Transactional
    public void recordTaxTransaction(
            JournalEntry journalEntry,
            String direction,
            String sourceType,
            UUID sourceId,
            LocalDate txDate,
            String hsnCode,
            BigDecimal taxable,
            BigDecimal cgst,
            BigDecimal sgst,
            BigDecimal igst
    ) {
        TaxTransaction tx = new TaxTransaction();
        tx.setTenantId(journalEntry.getTenantId());
        tx.setJournalEntry(journalEntry);
        tx.setTaxDirection(direction);
        tx.setSourceType(sourceType);
        tx.setSourceId(sourceId);
        tx.setTxDate(txDate);
        tx.setHsnCode(hsnCode);
        tx.setTaxableAmount(taxable);
        tx.setCgstAmount(cgst);
        tx.setSgstAmount(sgst);
        tx.setIgstAmount(igst);
        taxTransactionRepository.save(tx);
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountingDtos.JournalEntryDto> listJournals(String sourceType, Pageable pageable) {
        Specification<JournalEntry> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (sourceType != null && !sourceType.isBlank()) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("sourceType"), sourceType.trim()));
        }
        return PageResponse.from(journalRepository.findAll(spec, pageable).map(AccountingService::toJournalDto));
    }

    @Transactional(readOnly = true)
    public List<AccountingDtos.TrialBalanceRow> getTrialBalance() {
        return journalLineRepository.summarizeTrialBalance().stream()
                .map(row -> {
                    BigDecimal dr = ScaleConstants.money((BigDecimal) row[5]);
                    BigDecimal cr = ScaleConstants.money((BigDecimal) row[6]);
                    return new AccountingDtos.TrialBalanceRow(
                            (UUID) row[0],
                            (String) row[1],
                            (String) row[2],
                            (AccountType) row[3],
                            (String) row[4],
                            dr,
                            cr,
                            dr.subtract(cr)
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AccountingDtos.CashbookEntryDto> getCashAndBankBook(LocalDate from, LocalDate to) {
        LocalDate start = from != null ? from : LocalDate.now().minusDays(30);
        LocalDate end = to != null ? to : LocalDate.now();
        return journalLineRepository.findCashAndBankEntries(
                        start, end, List.of(SystemAccountRole.CASH, SystemAccountRole.BANK))
                .stream()
                .map(jl -> new AccountingDtos.CashbookEntryDto(
                        jl.getJournalEntry().getId(),
                        jl.getJournalEntry().getEntryNo(),
                        jl.getJournalEntry().getEntryDate(),
                        jl.getAccount().getCode(),
                        jl.getAccount().getName(),
                        jl.getJournalEntry().getDescription(),
                        jl.getDebit(),
                        jl.getCredit()
                ))
                .toList();
    }

    private String nextEntryNo(UUID tenantId, LocalDate date) {
        long seq = journalRepository.countByTenantId(tenantId) + 1;
        return "JRN-" + date.getYear() + "-" + String.format("%06d", seq);
    }

    private static AccountingDtos.LedgerAccountDto toAccountDto(LedgerAccount a) {
        return new AccountingDtos.LedgerAccountDto(
                a.getId(), a.getCode(), a.getName(), a.getAccountType(),
                a.getAccountGroup(), a.getSystemRole(), a.isSystem(), a.isActive()
        );
    }

    public static AccountingDtos.JournalEntryDto toJournalDto(JournalEntry je) {
        var lines = je.getLines().stream()
                .map(l -> new AccountingDtos.JournalLineDto(
                        l.getId(), l.getAccount().getId(), l.getAccount().getCode(), l.getAccount().getName(),
                        l.getPartyType(), l.getPartyId(), l.getDebit(), l.getCredit(), l.getNarration()
                ))
                .toList();
        return new AccountingDtos.JournalEntryDto(
                je.getId(), je.getEntryNo(), je.getEntryDate(), je.getSourceType(), je.getSourceId(),
                je.getDescription(), je.getStatus(), je.getReversalOfId(),
                je.getTotalDebit(), je.getTotalCredit(), lines, je.getCreatedAt(), je.getCreatedBy()
        );
    }
}
