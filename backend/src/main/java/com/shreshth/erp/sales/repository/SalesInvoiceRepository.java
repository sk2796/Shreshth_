package com.shreshth.erp.sales.repository;

import com.shreshth.erp.sales.entity.SalesInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface SalesInvoiceRepository extends JpaRepository<SalesInvoice, UUID>, JpaSpecificationExecutor<SalesInvoice> {
    long countByTenantId(UUID tenantId);
    List<SalesInvoice> findByCustomerIdOrderByInvoiceDateAsc(UUID customerId);
}
