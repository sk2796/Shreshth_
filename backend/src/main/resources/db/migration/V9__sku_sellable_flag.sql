-- Phase 8.1: Add sellable flag to SKUs to control customer sales visibility

ALTER TABLE skus
    ADD COLUMN sellable BOOLEAN NOT NULL DEFAULT true;

UPDATE skus s
SET sellable = false
FROM products p
WHERE s.product_id = p.id
  AND p.item_type IN ('RAW_MATERIAL', 'PACKAGING_MATERIAL');
