package com.shreshth.erp.inventory;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface StockBatchRepository extends JpaRepository<StockBatch, UUID>, JpaSpecificationExecutor<StockBatch> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT b FROM StockBatch b
            WHERE b.sku.id = :skuId
              AND b.warehouse.id = :warehouseId
              AND b.status = com.shreshth.erp.inventory.BatchStatus.AVAILABLE
              AND b.qualityStatus = com.shreshth.erp.inventory.QualityStatus.RELEASED
              AND b.remainingQty > 0
            ORDER BY b.receivedDate ASC, b.createdAt ASC, b.id ASC
            """)
    List<StockBatch> findAvailableForFifo(@Param("skuId") UUID skuId, @Param("warehouseId") UUID warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT b FROM StockBatch b
            WHERE b.sku.id = :skuId
              AND b.warehouse.id = :warehouseId
              AND b.status = com.shreshth.erp.inventory.BatchStatus.AVAILABLE
              AND b.qualityStatus = com.shreshth.erp.inventory.QualityStatus.RELEASED
              AND b.remainingQty > 0
            ORDER BY b.expiryDate ASC NULLS LAST, b.receivedDate ASC, b.createdAt ASC, b.id ASC
            """)
    List<StockBatch> findAvailableForFefo(@Param("skuId") UUID skuId, @Param("warehouseId") UUID warehouseId);

    @Query("""
            SELECT COALESCE(SUM(b.remainingQty), 0)
            FROM StockBatch b
            WHERE b.sku.id = :skuId
              AND b.warehouse.id = :warehouseId
              AND b.qualityStatus <> com.shreshth.erp.inventory.QualityStatus.REJECTED
            """)
    BigDecimal sumBalance(@Param("skuId") UUID skuId, @Param("warehouseId") UUID warehouseId);

    @Query("""
            SELECT s.id, s.code, s.name, p.itemType, w.id, w.code, w.name, w.warehouseType,
                   COALESCE(SUM(b.remainingQty), 0),
                   COALESCE(SUM(b.remainingPackCount), 0),
                   COALESCE(SUM(b.remainingQty * b.unitCost), 0),
                   s.reorderLevelQty
            FROM StockBatch b
            JOIN b.sku s
            JOIN s.product p
            JOIN b.warehouse w
            WHERE b.remainingQty > 0
              AND b.qualityStatus <> com.shreshth.erp.inventory.QualityStatus.REJECTED
            GROUP BY s.id, s.code, s.name, p.itemType, w.id, w.code, w.name, w.warehouseType, s.reorderLevelQty
            ORDER BY s.code ASC, w.code ASC
            """)
    List<Object[]> summarizeStockOnHand();

    @Query("""
            SELECT b FROM StockBatch b
            JOIN FETCH b.sku s
            JOIN FETCH s.product p
            JOIN FETCH b.warehouse w
            WHERE b.itemType IN (com.shreshth.erp.masters.entity.ItemType.SEMI_FINISHED, com.shreshth.erp.masters.entity.ItemType.FINISHED_GOOD)
              AND b.remainingQty > 0
              AND b.qualityStatus <> com.shreshth.erp.inventory.QualityStatus.REJECTED
            ORDER BY b.expiryDate ASC NULLS LAST, b.receivedDate ASC, b.createdAt ASC
            """)
    List<StockBatch> findActiveFinishedGoodsBatches();
}
