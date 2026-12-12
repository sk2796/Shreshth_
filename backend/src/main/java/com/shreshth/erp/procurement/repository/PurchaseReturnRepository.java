package com.shreshth.erp.procurement.repository;

import com.shreshth.erp.procurement.entity.PurchaseReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface PurchaseReturnRepository extends JpaRepository<PurchaseReturn, UUID>, JpaSpecificationExecutor<PurchaseReturn> {
    long countByTenantId(UUID tenantId);
    List<PurchaseReturn> findByVendorIdOrderByReturnDateAsc(UUID vendorId);
}
