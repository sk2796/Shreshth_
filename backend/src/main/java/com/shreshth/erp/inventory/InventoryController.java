package com.shreshth.erp.inventory;

import com.shreshth.erp.approvals.ApprovalService;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.entity.ItemType;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory")
@Tag(name = "Inventory & Stock Ledger", description = "Batch-wise FIFO/FEFO stock, transfers, adjustments, and append-only ledger")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public List<InventoryDtos.StockSummaryRow> summary() {
        return inventoryService.getStockSummary();
    }

    @GetMapping("/finished-goods")
    @PreAuthorize("isAuthenticated()")
    public List<InventoryDtos.FinishedGoodsStockRow> finishedGoodsSummary() {
        return inventoryService.getFinishedGoodsSummary();
    }

    @GetMapping("/batches/expiring")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<InventoryDtos.StockBatchDto> expiringBatches(
            @RequestParam(defaultValue = "45") int withinDays,
            @PageableDefault(size = 25, sort = "expiryDate", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return inventoryService.listExpiringBatches(withinDays, pageable);
    }

    @PostMapping("/batches/{id}/quality")
    @PreAuthorize("hasAnyRole('ADMIN', 'PACKAGING', 'STOREKEEPER', 'PRODUCTION')")
    public InventoryDtos.StockBatchDto updateBatchQuality(
            @PathVariable UUID id,
            @Valid @RequestBody InventoryDtos.UpdateBatchQualityRequest request
    ) {
        QualityStatus next = InventoryService.parseQualityStatus(request.qualityStatus());
        return InventoryService.toBatchDto(inventoryService.updateQualityStatus(id, next, request.remarks()));
    }

    @GetMapping("/batches")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<InventoryDtos.StockBatchDto> listBatches(
            @RequestParam(required = false) UUID skuId,
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(required = false) ItemType itemType,
            @RequestParam(required = false) BatchStatus status,
            @PageableDefault(size = 25, sort = "receivedDate", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return inventoryService.listBatches(skuId, warehouseId, itemType, status, pageable);
    }

    @GetMapping("/ledger")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<InventoryDtos.StockTransactionDto> ledger(
            @RequestParam(required = false) UUID skuId,
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(required = false) StockTxType txType,
            @PageableDefault(size = 30, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return inventoryService.listTransactions(skuId, warehouseId, txType, pageable);
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'STOREKEEPER', 'PRODUCTION', 'PACKAGING')")
    public InventoryDtos.StockTransferDto transfer(@Valid @RequestBody InventoryDtos.StockTransferRequest request) {
        return inventoryService.transferStock(request);
    }

    @GetMapping("/adjustments")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<InventoryDtos.StockAdjustmentDto> listAdjustments(
            @PageableDefault(size = 25, sort = "adjustmentDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return inventoryService.listAdjustments(pageable);
    }

    @PostMapping("/adjustments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'STOREKEEPER', 'PRODUCTION', 'ACCOUNTS')")
    public InventoryDtos.StockAdjustmentDto requestAdjustment(@Valid @RequestBody InventoryDtos.StockAdjustmentRequest request) {
        return inventoryService.requestAdjustment(request);
    }

    @PostMapping("/adjustments/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public InventoryDtos.StockAdjustmentDto approveAdjustment(
            @PathVariable UUID id,
            @RequestBody(required = false) ApprovalService.DecisionRequest req
    ) {
        return inventoryService.approveAdjustment(id, req != null ? req.comments() : null);
    }

    @PostMapping("/adjustments/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public InventoryDtos.StockAdjustmentDto rejectAdjustment(
            @PathVariable UUID id,
            @RequestBody(required = false) ApprovalService.DecisionRequest req
    ) {
        return inventoryService.rejectAdjustment(id, req != null ? req.comments() : null);
    }
}
