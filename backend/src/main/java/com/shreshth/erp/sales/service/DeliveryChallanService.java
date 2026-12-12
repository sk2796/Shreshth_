package com.shreshth.erp.sales.service;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.accounting.AccountingSeedService;
import com.shreshth.erp.accounting.AccountingService;
import com.shreshth.erp.accounting.JournalEntry;
import com.shreshth.erp.accounting.SystemAccountRole;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.InventoryDtos;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.masters.entity.Customer;
import com.shreshth.erp.masters.entity.ItemType;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.repository.CustomerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.sales.dto.SalesDtos;
import com.shreshth.erp.sales.entity.DeliveryChallan;
import com.shreshth.erp.sales.entity.DeliveryChallanLine;
import com.shreshth.erp.sales.entity.SalesOrder;
import com.shreshth.erp.sales.entity.SalesOrderLine;
import com.shreshth.erp.sales.repository.DeliveryChallanRepository;
import com.shreshth.erp.sales.repository.SalesOrderRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class DeliveryChallanService {

    private final DeliveryChallanRepository challanRepository;
    private final SalesOrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final WarehouseRepository warehouseRepository;
    private final SkuRepository skuRepository;
    private final InventoryService inventoryService;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final AuditService auditService;

    public DeliveryChallanService(
            DeliveryChallanRepository challanRepository,
            SalesOrderRepository orderRepository,
            CustomerRepository customerRepository,
            WarehouseRepository warehouseRepository,
            SkuRepository skuRepository,
            InventoryService inventoryService,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            AuditService auditService
    ) {
        this.challanRepository = challanRepository;
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
        this.warehouseRepository = warehouseRepository;
        this.skuRepository = skuRepository;
        this.inventoryService = inventoryService;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SalesDtos.DeliveryChallanDto> list(Pageable pageable) {
        return PageResponse.from(challanRepository.findAll(pageable).map(DeliveryChallanService::toDto));
    }

    @Transactional
    public SalesDtos.DeliveryChallanDto dispatch(SalesDtos.CreateDeliveryChallanRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));
        SalesOrder salesOrder = request.salesOrderId() != null
                ? orderRepository.findById(request.salesOrderId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Sales order not found"))
                : null;

        if (salesOrder != null) {
            if (salesOrder.isCreditOverridePending() && !salesOrder.isCreditOverrideApproved()) {
                throw new DomainException.BusinessRuleViolationException(
                        "Sales order " + salesOrder.getOrderNo() + " is on credit hold and requires admin override approval");
            }
            if (salesOrder.isDiscountOverridePending()) {
                throw new DomainException.BusinessRuleViolationException(
                        "Sales order " + salesOrder.getOrderNo() + " has a pending discount override approval");
            }
        }

        DeliveryChallan challan = new DeliveryChallan();
        challan.setChallanNo("DC-" + request.dispatchDate().getYear() + "-"
                + String.format("%05d", challanRepository.countByTenantId(tenantId) + 1));
        challan.setDispatchDate(request.dispatchDate());
        challan.setCustomer(customer);
        challan.setSalesOrder(salesOrder);
        challan.setWarehouse(warehouse);
        challan.setVehicleNo(request.vehicleNo());
        challan.setTransporterName(request.transporterName());
        challan.setLrNo(request.lrNo());
        challan.setEwayBillNo(request.ewayBillNo());
        challan.setRemarks(request.remarks());

        BigDecimal totalCogs = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal packedFgCogs = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal bulkFgCogs = ScaleConstants.money(BigDecimal.ZERO);

        for (SalesDtos.DispatchLineRequest lr : request.lines()) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found"));
            SalesOrderLine soLine = resolveSoLine(salesOrder, lr.salesOrderLineId(), sku.getId());
            if (soLine != null) {
                int remainingToDispatch = soLine.getOrderedPacks() - soLine.getDispatchedPacks();
                if (lr.packs() > remainingToDispatch) {
                    throw new DomainException.BusinessRuleViolationException(
                            "Dispatch packs (" + lr.packs() + ") exceed remaining SO quantity (" + remainingToDispatch + ")");
                }
                soLine.setDispatchedPacks(soLine.getDispatchedPacks() + lr.packs());
            }

            BigDecimal reqQtyKg = ScaleConstants.weight(sku.getPackWeightKg().multiply(BigDecimal.valueOf(lr.packs())));
            // Strict FEFO dispatch from RELEASED + AVAILABLE batches only (HOLD / REJECTED blocked inside consumeFifo)
            List<InventoryDtos.ConsumedBatchSlice> slices = inventoryService.consumeFifo(
                    sku.getId(),
                    warehouse.getId(),
                    reqQtyKg,
                    request.dispatchDate(),
                    StockTxType.SALES_DISPATCH,
                    "DeliveryChallan",
                    challan.getId(),
                    "Dispatched to " + customer.getName() + " (" + challan.getChallanNo() + ")",
                    true
            );

            for (InventoryDtos.ConsumedBatchSlice slice : slices) {
                int slicePacks = sku.getPackWeightKg().compareTo(BigDecimal.ZERO) > 0
                        ? slice.quantityConsumed().divide(sku.getPackWeightKg(), 0, ScaleConstants.ROUNDING_MODE).intValue()
                        : lr.packs();
                DeliveryChallanLine line = new DeliveryChallanLine();
                line.setTenantId(tenantId);
                line.setChallan(challan);
                line.setSalesOrderLine(soLine);
                line.setSku(sku);
                line.setBatch(slice.batch());
                line.setDispatchedPacks(slicePacks);
                line.setDispatchedQtyKg(slice.quantityConsumed());
                line.setUnitCostPerKg(slice.unitCost());
                line.setCogsAmount(slice.totalCost());
                challan.getLines().add(line);

                totalCogs = totalCogs.add(slice.totalCost());
                if (sku.getProduct().getItemType() == ItemType.SEMI_FINISHED) {
                    bulkFgCogs = bulkFgCogs.add(slice.totalCost());
                } else {
                    packedFgCogs = packedFgCogs.add(slice.totalCost());
                }
            }
        }

        challan.setTotalCogs(totalCogs);
        DeliveryChallan saved = challanRepository.saveAndFlush(challan);

        if (totalCogs.compareTo(BigDecimal.ZERO) > 0) {
            var cogsAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.COGS);
            var packedAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.PACKED_FG_INVENTORY);
            var bulkAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.BULK_FG_INVENTORY);

            List<AccountingDtos.JournalLineCommand> jLines = new ArrayList<>();
            jLines.add(new AccountingDtos.JournalLineCommand(cogsAcc.getId(), null, null,
                    totalCogs, BigDecimal.ZERO, "COGS for dispatch " + saved.getChallanNo()));
            if (packedFgCogs.compareTo(BigDecimal.ZERO) > 0) {
                jLines.add(new AccountingDtos.JournalLineCommand(packedAcc.getId(), null, null,
                        BigDecimal.ZERO, packedFgCogs, "Packed FG dispatched " + saved.getChallanNo()));
            }
            if (bulkFgCogs.compareTo(BigDecimal.ZERO) > 0) {
                jLines.add(new AccountingDtos.JournalLineCommand(bulkAcc.getId(), null, null,
                        BigDecimal.ZERO, bulkFgCogs, "Bulk/Byproduct dispatched " + saved.getChallanNo()));
            }
            JournalEntry je = accountingService.postJournal(
                    request.dispatchDate(), "SALES_DISPATCH", saved.getId(),
                    "Delivery Challan " + saved.getChallanNo() + " (" + customer.getName() + ")", jLines);
            saved.setJournalEntryId(je.getId());
            saved = challanRepository.saveAndFlush(saved);
        }

        if (salesOrder != null) {
            boolean allDispatched = salesOrder.getLines().stream()
                    .allMatch(l -> l.getDispatchedPacks() >= l.getOrderedPacks());
            salesOrder.setStatus(allDispatched ? "DISPATCHED" : "PARTIALLY_DISPATCHED");
            orderRepository.save(salesOrder);
        }

        SalesDtos.DeliveryChallanDto dto = toDto(saved);
        auditService.record("DeliveryChallan", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Dispatched challan " + saved.getChallanNo() + " to " + customer.getName());
        return dto;
    }

    private SalesOrderLine resolveSoLine(SalesOrder order, UUID lineId, UUID skuId) {
        if (order == null) return null;
        if (lineId != null) {
            return order.getLines().stream().filter(l -> l.getId().equals(lineId)).findFirst()
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Sales order line not found"));
        }
        return order.getLines().stream().filter(l -> l.getSku().getId().equals(skuId)).findFirst().orElse(null);
    }

    public static SalesDtos.DeliveryChallanDto toDto(DeliveryChallan c) {
        var lines = c.getLines().stream()
                .map(l -> new SalesDtos.DeliveryChallanLineDto(
                        l.getId(), l.getSku().getId(), l.getSku().getCode(), l.getSku().getName(),
                        l.getBatch().getId(), l.getBatch().getBatchNumber(),
                        l.getDispatchedPacks(), l.getDispatchedQtyKg(),
                        l.getUnitCostPerKg(), l.getCogsAmount()))
                .toList();
        return new SalesDtos.DeliveryChallanDto(
                c.getId(), c.getChallanNo(), c.getDispatchDate(),
                c.getCustomer().getId(), c.getCustomer().getCode(), c.getCustomer().getName(),
                c.getSalesOrder() != null ? c.getSalesOrder().getId() : null,
                c.getSalesOrder() != null ? c.getSalesOrder().getOrderNo() : null,
                c.getWarehouse().getId(), c.getWarehouse().getCode(),
                c.getVehicleNo(), c.getTransporterName(), c.getLrNo(), c.getEwayBillNo(),
                c.getTotalCogs(), c.getStatus(), c.getRemarks(), lines);
    }
}
