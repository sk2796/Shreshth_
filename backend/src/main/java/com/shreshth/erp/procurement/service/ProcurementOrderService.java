package com.shreshth.erp.procurement.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.TaxRate;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.TaxRateRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.entity.PurchaseIndent;
import com.shreshth.erp.procurement.entity.PurchaseIndentLine;
import com.shreshth.erp.procurement.entity.PurchaseOrder;
import com.shreshth.erp.procurement.entity.PurchaseOrderLine;
import com.shreshth.erp.procurement.repository.PurchaseIndentRepository;
import com.shreshth.erp.procurement.repository.PurchaseOrderRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class ProcurementOrderService {

    private final PurchaseIndentRepository indentRepository;
    private final PurchaseOrderRepository poRepository;
    private final FarmerRepository vendorRepository;
    private final WarehouseRepository warehouseRepository;
    private final SkuRepository skuRepository;
    private final TaxRateRepository taxRateRepository;
    private final AuditService auditService;

    public ProcurementOrderService(
            PurchaseIndentRepository indentRepository,
            PurchaseOrderRepository poRepository,
            FarmerRepository vendorRepository,
            WarehouseRepository warehouseRepository,
            SkuRepository skuRepository,
            TaxRateRepository taxRateRepository,
            AuditService auditService
    ) {
        this.indentRepository = indentRepository;
        this.poRepository = poRepository;
        this.vendorRepository = vendorRepository;
        this.warehouseRepository = warehouseRepository;
        this.skuRepository = skuRepository;
        this.taxRateRepository = taxRateRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProcurementDtos.IndentDto> listIndents(Pageable pageable) {
        return PageResponse.from(indentRepository.findAll(pageable).map(ProcurementOrderService::toIndentDto));
    }

    @Transactional
    public ProcurementDtos.IndentDto createIndent(ProcurementDtos.IndentRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        PurchaseIndent indent = new PurchaseIndent();
        indent.setIndentNo("IND-" + request.indentDate().getYear() + "-"
                + String.format("%05d", indentRepository.countByTenantId(tenantId) + 1));
        indent.setIndentDate(request.indentDate());
        indent.setRequiredBy(request.requiredBy());
        indent.setDepartment(request.department().trim());
        indent.setStatus("OPEN");
        indent.setRemarks(request.remarks());

        for (ProcurementDtos.IndentLineRequest lr : request.lines()) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found: " + lr.skuId()));
            PurchaseIndentLine line = new PurchaseIndentLine();
            line.setTenantId(tenantId);
            line.setIndent(indent);
            line.setSku(sku);
            line.setRequestedQty(lr.requestedQty());
            line.setRemarks(lr.remarks());
            indent.getLines().add(line);
        }

        PurchaseIndent saved = indentRepository.save(indent);
        ProcurementDtos.IndentDto dto = toIndentDto(saved);
        auditService.record("PurchaseIndent", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created indent " + saved.getIndentNo());
        return dto;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProcurementDtos.PoDto> listOrders(Pageable pageable) {
        return PageResponse.from(poRepository.findAll(pageable).map(ProcurementOrderService::toPoDto));
    }

    @Transactional(readOnly = true)
    public ProcurementDtos.PoDto getOrder(UUID id) {
        return toPoDto(poRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Purchase order not found")));
    }

    @Transactional
    public ProcurementDtos.PoDto createOrder(ProcurementDtos.PoRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Farmer vendor = vendorRepository.findById(request.vendorId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Vendor not found"));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNo("PO-" + request.poDate().getYear() + "-"
                + String.format("%05d", poRepository.countByTenantId(tenantId) + 1));
        po.setPoDate(request.poDate());
        po.setExpectedDate(request.expectedDate());
        po.setVendor(vendor);
        po.setWarehouse(warehouse);
        po.setIndentId(request.indentId());
        po.setStatus("DRAFT");
        po.setRemarks(request.remarks());

        BigDecimal total = ScaleConstants.money(BigDecimal.ZERO);
        for (ProcurementDtos.PoLineRequest lr : request.lines()) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found: " + lr.skuId()));
            TaxRate taxRate = taxRateRepository.findById(lr.taxRateId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tax rate not found: " + lr.taxRateId()));
            BigDecimal qty = ScaleConstants.weight(lr.orderedQty());
            BigDecimal rate = ScaleConstants.money(lr.unitRate());
            BigDecimal baseAmt = ScaleConstants.money(qty.multiply(rate));
            BigDecimal taxAmt = ScaleConstants.money(baseAmt.multiply(taxRate.getIgstPercent())
                    .divide(new BigDecimal("100"), ScaleConstants.MONEY_SCALE, ScaleConstants.ROUNDING_MODE));
            BigDecimal lineAmt = baseAmt.add(taxAmt);

            PurchaseOrderLine line = new PurchaseOrderLine();
            line.setTenantId(tenantId);
            line.setPurchaseOrder(po);
            line.setSku(sku);
            line.setOrderedQty(qty);
            line.setUnitRate(rate);
            line.setTaxRate(taxRate);
            line.setLineAmount(lineAmt);
            po.getLines().add(line);
            total = total.add(lineAmt);
        }
        po.setTotalAmount(total);

        if (request.indentId() != null) {
            indentRepository.findById(request.indentId()).ifPresent(ind -> {
                ind.setStatus("ORDERED");
                indentRepository.save(ind);
            });
        }

        PurchaseOrder saved = poRepository.save(po);
        ProcurementDtos.PoDto dto = toPoDto(saved);
        auditService.record("PurchaseOrder", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created PO " + saved.getPoNo());
        return dto;
    }

    @Transactional
    public ProcurementDtos.PoDto approveOrder(UUID id) {
        PurchaseOrder po = poRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Purchase order not found"));
        if (!"DRAFT".equals(po.getStatus())) {
            throw new DomainException.BusinessRuleViolationException("Only DRAFT POs can be approved");
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        po.setStatus("APPROVED");
        po.setApprovedBy(auth != null ? auth.getName() : "system");
        po.setApprovedAt(Instant.now());
        PurchaseOrder saved = poRepository.save(po);
        ProcurementDtos.PoDto dto = toPoDto(saved);
        auditService.record("PurchaseOrder", saved.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Approved PO " + saved.getPoNo());
        return dto;
    }

    public static ProcurementDtos.IndentDto toIndentDto(PurchaseIndent i) {
        var lines = i.getLines().stream()
                .map(l -> new ProcurementDtos.IndentLineDto(
                        l.getId(), l.getSku().getId(), l.getSku().getCode(), l.getSku().getName(),
                        l.getRequestedQty(), l.getOrderedQty(), l.getRemarks()))
                .toList();
        return new ProcurementDtos.IndentDto(
                i.getId(), i.getIndentNo(), i.getIndentDate(), i.getRequiredBy(),
                i.getDepartment(), i.getStatus(), i.getRemarks(), lines);
    }

    public static ProcurementDtos.PoDto toPoDto(PurchaseOrder po) {
        var lines = po.getLines().stream()
                .map(l -> new ProcurementDtos.PoLineDto(
                        l.getId(), l.getSku().getId(), l.getSku().getCode(), l.getSku().getName(),
                        l.getOrderedQty(), l.getReceivedQty(), l.getUnitRate(),
                        l.getTaxRate().getId(), l.getTaxRate().getCode(), l.getLineAmount()))
                .toList();
        return new ProcurementDtos.PoDto(
                po.getId(), po.getPoNo(), po.getPoDate(), po.getExpectedDate(),
                po.getVendor().getId(), po.getVendor().getCode(), po.getVendor().getName(),
                po.getWarehouse().getId(), po.getWarehouse().getCode(), po.getIndentId(),
                po.getStatus(), po.getApprovedBy(), po.getApprovedAt(),
                po.getTotalAmount(), po.getRemarks(), lines);
    }
}
