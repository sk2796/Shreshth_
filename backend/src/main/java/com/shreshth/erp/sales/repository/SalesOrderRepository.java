package com.shreshth.erp.sales.repository;

import com.shreshth.erp.sales.entity.SalesOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, UUID>, JpaSpecificationExecutor<SalesOrder> {
    long countByTenantId(UUID tenantId);
    List<SalesOrder> findByCustomerIdOrderByOrderDateDesc(UUID customerId);
}
