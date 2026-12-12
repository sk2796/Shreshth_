package com.shreshth.erp.accounting;

import com.shreshth.erp.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounting")
@Tag(name = "Accounting", description = "Double-entry Chart of Accounts, Journal Entries, Trial Balance, and Cashbook")
public class AccountingController {

    private final AccountingService accountingService;

    public AccountingController(AccountingService accountingService) {
        this.accountingService = accountingService;
    }

    @GetMapping("/accounts")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'VIEWER')")
    public PageResponse<AccountingDtos.LedgerAccountDto> listAccounts(
            @RequestParam(required = false) AccountType type,
            @PageableDefault(size = 50, sort = "code", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return accountingService.listAccounts(type, pageable);
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS')")
    public AccountingDtos.LedgerAccountDto createAccount(@Valid @RequestBody AccountingDtos.CreateAccountRequest request) {
        return accountingService.createAccount(request);
    }

    @GetMapping("/journals")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'VIEWER')")
    public PageResponse<AccountingDtos.JournalEntryDto> listJournals(
            @RequestParam(required = false) String sourceType,
            @PageableDefault(size = 25, sort = "entryDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return accountingService.listJournals(sourceType, pageable);
    }

    @PostMapping("/journals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS')")
    public AccountingDtos.JournalEntryDto postManualJournal(@Valid @RequestBody AccountingDtos.ManualJournalRequest request) {
        return accountingService.postManualJournal(request);
    }

    @PostMapping("/journals/{id}/reverse")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS')")
    public AccountingDtos.JournalEntryDto reverseJournal(
            @PathVariable UUID id,
            @Valid @RequestBody AccountingDtos.ReverseJournalRequest request
    ) {
        return accountingService.reverseJournal(id, request);
    }

    @GetMapping("/trial-balance")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'VIEWER')")
    public List<AccountingDtos.TrialBalanceRow> trialBalance() {
        return accountingService.getTrialBalance();
    }

    @GetMapping("/cashbook")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTS', 'VIEWER')")
    public List<AccountingDtos.CashbookEntryDto> cashbook(
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to
    ) {
        return accountingService.getCashAndBankBook(from, to);
    }
}
