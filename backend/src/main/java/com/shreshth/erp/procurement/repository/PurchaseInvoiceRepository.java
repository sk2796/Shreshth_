package com.shreshth.erp.procurement.repository;

import com.shreshth.erp.procurement.entity.PurchaseInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface PurchaseInvoiceRepository extends JpaRepository<PurchaseInvoice, UUID>, JpaSpecificationExecutor<PurchaseInvoice> {
    long countByTenantId(UUID tenantId);
    List<PurchaseInvoice> findByVendorIdOrderByInvoiceDateAsc(UUID vendorId);
}
