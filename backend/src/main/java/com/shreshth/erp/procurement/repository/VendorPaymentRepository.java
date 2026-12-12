package com.shreshth.erp.procurement.repository;

import com.shreshth.erp.procurement.entity.VendorPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface VendorPaymentRepository extends JpaRepository<VendorPayment, UUID>, JpaSpecificationExecutor<VendorPayment> {
    long countByTenantId(UUID tenantId);
    List<VendorPayment> findByVendorIdOrderByPaymentDateAsc(UUID vendorId);
}
