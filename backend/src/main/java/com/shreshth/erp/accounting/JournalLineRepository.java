package com.shreshth.erp.accounting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface JournalLineRepository extends JpaRepository<JournalLine, UUID> {

    @Query("""
            SELECT jl FROM JournalLine jl
            JOIN FETCH jl.journalEntry je
            JOIN FETCH jl.account a
            WHERE je.entryDate BETWEEN :from AND :to
              AND a.systemRole IN (:roles)
            ORDER BY je.entryDate DESC, je.createdAt DESC
            """)
    List<JournalLine> findCashAndBankEntries(
            @Param("from") LocalDate from,
            @Param("to") LocalDate to,
            @Param("roles") List<SystemAccountRole> roles
    );

    @Query("""
            SELECT a.id, a.code, a.name, a.accountType, a.accountGroup,
                   COALESCE(SUM(jl.debit), 0), COALESCE(SUM(jl.credit), 0)
            FROM LedgerAccount a
            LEFT JOIN JournalLine jl ON jl.account.id = a.id
            GROUP BY a.id, a.code, a.name, a.accountType, a.accountGroup
            ORDER BY a.code ASC
            """)
    List<Object[]> summarizeTrialBalance();
}
