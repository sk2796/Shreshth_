package com.shreshth.erp.procurement.repository;

import com.shreshth.erp.procurement.entity.GoodsReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface GoodsReceiptRepository extends JpaRepository<GoodsReceipt, UUID>, JpaSpecificationExecutor<GoodsReceipt> {
    long countByTenantId(UUID tenantId);

    @Query("""
            SELECT grn FROM GoodsReceipt grn
            JOIN FETCH grn.lines l
            WHERE grn.status = 'POSTED'
              AND l.invoicedQty < l.acceptedQty
            ORDER BY grn.receiptDate ASC
            """)
    List<GoodsReceipt> findGrnsWithPendingInvoicing();
}
