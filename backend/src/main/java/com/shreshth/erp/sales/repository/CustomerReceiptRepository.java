package com.shreshth.erp.sales.repository;

import com.shreshth.erp.sales.entity.CustomerReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface CustomerReceiptRepository extends JpaRepository<CustomerReceipt, UUID>, JpaSpecificationExecutor<CustomerReceipt> {
    long countByTenantId(UUID tenantId);
    List<CustomerReceipt> findByCustomerIdOrderByReceiptDateAsc(UUID customerId);
}
