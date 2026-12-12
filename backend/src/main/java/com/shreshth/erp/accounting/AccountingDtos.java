package com.shreshth.erp.accounting;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class AccountingDtos {

    private AccountingDtos() {
    }

    public record LedgerAccountDto(
            UUID id, String code, String name, AccountType accountType,
            String accountGroup, SystemAccountRole systemRole, boolean system, boolean active
    ) {}

    public record CreateAccountRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 160) String name,
            @NotNull AccountType accountType,
            @NotBlank @Size(max = 80) String accountGroup
    ) {}

    public record JournalLineCommand(
            UUID accountId,
            String partyType,
            UUID partyId,
            BigDecimal debit,
            BigDecimal credit,
            String narration
    ) {}

    public record JournalLineDto(
            UUID id, UUID accountId, String accountCode, String accountName,
            String partyType, UUID partyId, BigDecimal debit, BigDecimal credit, String narration
    ) {}

    public record JournalEntryDto(
            UUID id, String entryNo, LocalDate entryDate, String sourceType, UUID sourceId,
            String description, String status, UUID reversalOfId,
            BigDecimal totalDebit, BigDecimal totalCredit,
            List<JournalLineDto> lines, Instant createdAt, String createdBy
    ) {}

    public record ManualJournalLineRequest(
            @NotNull UUID accountId,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal debit,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal credit,
            @Size(max = 250) String narration
    ) {}

    public record ManualJournalRequest(
            @NotNull LocalDate entryDate,
            @NotBlank @Size(max = 300) String description,
            @NotEmpty @Valid List<ManualJournalLineRequest> lines
    ) {}

    public record ReverseJournalRequest(
            @NotNull LocalDate reversalDate,
            @NotBlank @Size(max = 250) String reason
    ) {}

    public record TrialBalanceRow(
            UUID accountId, String accountCode, String accountName,
            AccountType accountType, String accountGroup,
            BigDecimal totalDebit, BigDecimal totalCredit, BigDecimal netBalance
    ) {}

    public record CashbookEntryDto(
            UUID journalId, String entryNo, LocalDate entryDate, String accountCode,
            String accountName, String description, BigDecimal debit, BigDecimal credit
    ) {}
}
