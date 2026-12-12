package com.shreshth.erp.sales.repository;

import com.shreshth.erp.sales.entity.SalesCreditNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface SalesCreditNoteRepository extends JpaRepository<SalesCreditNote, UUID>, JpaSpecificationExecutor<SalesCreditNote> {
    long countByTenantId(UUID tenantId);
    List<SalesCreditNote> findByCustomerIdOrderByNoteDateAsc(UUID customerId);
}
