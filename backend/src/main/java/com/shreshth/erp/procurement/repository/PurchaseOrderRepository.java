package com.shreshth.erp.procurement.repository;

import com.shreshth.erp.procurement.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID>, JpaSpecificationExecutor<PurchaseOrder> {
    long countByTenantId(UUID tenantId);

    @Query("""
            SELECT po FROM PurchaseOrder po
            JOIN FETCH po.lines l
            WHERE po.status IN ('APPROVED', 'PARTIALLY_RECEIVED')
              AND l.receivedQty < l.orderedQty
            ORDER BY po.poDate ASC
            """)
    List<PurchaseOrder> findOrdersWithPendingReceipts();
}
