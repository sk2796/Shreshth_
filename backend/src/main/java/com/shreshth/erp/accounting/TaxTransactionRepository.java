package com.shreshth.erp.accounting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TaxTransactionRepository extends JpaRepository<TaxTransaction, UUID> {
}
