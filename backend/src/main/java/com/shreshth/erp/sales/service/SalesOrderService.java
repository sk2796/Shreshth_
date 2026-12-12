package com.shreshth.erp.sales.service;

import com.shreshth.erp.approvals.ApprovalService;
import com.shreshth.erp.approvals.ApprovalStatus;
import com.shreshth.erp.approvals.ApprovalType;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.*;
import com.shreshth.erp.masters.repository.*;
import com.shreshth.erp.sales.dto.SalesDtos;
import com.shreshth.erp.sales.entity.Quotation;
import com.shreshth.erp.sales.entity.QuotationLine;
import com.shreshth.erp.sales.entity.SalesOrder;
import com.shreshth.erp.sales.entity.SalesOrderLine;
import com.shreshth.erp.sales.repository.*;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantContext;
import com.shreshth.erp.tenant.TenantRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class SalesOrderService {

    private static final BigDecimal MAX_STANDARD_DISCOUNT_PCT = new BigDecimal("10.000");

    private final QuotationRepository quotationRepository;
    private final SalesOrderRepository orderRepository;
    private final SalesInvoiceRepository invoiceRepository;
    private final CustomerReceiptRepository receiptRepository;
    private final CustomerRepository customerRepository;
    private final PriceListRepository priceListRepository;
    private final WarehouseRepository warehouseRepository;
    private final SkuRepository skuRepository;
    private final TaxRateRepository taxRateRepository;
    private final TenantRepository tenantRepository;
    private final ApprovalService approvalService;
    private final AuditService auditService;

    public SalesOrderService(
            QuotationRepository quotationRepository,
            SalesOrderRepository orderRepository,
            SalesInvoiceRepository invoiceRepository,
            CustomerReceiptRepository receiptRepository,
            CustomerRepository customerRepository,
            PriceListRepository priceListRepository,
            WarehouseRepository warehouseRepository,
            SkuRepository skuRepository,
            TaxRateRepository taxRateRepository,
            TenantRepository tenantRepository,
            ApprovalService approvalService,
            AuditService auditService
    ) {
        this.quotationRepository = quotationRepository;
        this.orderRepository = orderRepository;
        this.invoiceRepository = invoiceRepository;
        this.receiptRepository = receiptRepository;
        this.customerRepository = customerRepository;
        this.priceListRepository = priceListRepository;
        this.warehouseRepository = warehouseRepository;
        this.skuRepository = skuRepository;
        this.taxRateRepository = taxRateRepository;
        this.tenantRepository = tenantRepository;
        this.approvalService = approvalService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SalesDtos.QuotationDto> listQuotations(Pageable pageable) {
        return PageResponse.from(quotationRepository.findAll(pageable).map(SalesOrderService::toQuotationDto));
    }

    @Transactional
    public SalesDtos.QuotationDto createQuotation(SalesDtos.CreateQuotationRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
        PriceList priceList = request.priceListId() != null
                ? priceListRepository.findById(request.priceListId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Price list not found"))
                : null;
        boolean interState = GstCalculator.isInterState(tenant.getStateCode(), customer.getStateCode());

        Quotation quote = new Quotation();
        quote.setQuoteNo("QUO-" + request.quoteDate().getYear() + "-"
                + String.format("%05d", quotationRepository.countByTenantId(tenantId) + 1));
        quote.setQuoteDate(request.quoteDate());
        quote.setValidUntil(request.validUntil());
        quote.setCustomer(customer);
        quote.setPriceList(priceList);
        quote.setStatus("OPEN");
        quote.setRemarks(request.remarks());

        BigDecimal subtotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal discountSum = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal taxSum = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal total = ScaleConstants.money(BigDecimal.ZERO);

        for (SalesDtos.SalesLineRequest lr : request.lines()) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found"));
            TaxRate taxRate = resolveTaxRate(sku, lr.taxRateId());
            BigDecimal rate = resolveRate(sku, priceList, lr.unitRate());
            BigDecimal discPct = lr.discountPct() != null ? lr.discountPct() : BigDecimal.ZERO;
            var res = GstCalculator.computeLine(lr.packs(), rate, discPct, taxRate, interState);

            QuotationLine line = new QuotationLine();
            line.setTenantId(tenantId);
            line.setQuotation(quote);
            line.setSku(sku);
            line.setQuantityPacks(lr.packs());
            line.setUnitRate(rate);
            line.setDiscountPct(discPct);
            line.setTaxRate(taxRate);
            line.setTaxableAmount(res.taxableAmount());
            line.setTaxAmount(res.totalTax());
            line.setLineTotal(res.lineTotal());
            quote.getLines().add(line);

            subtotal = subtotal.add(res.grossAmount());
            discountSum = discountSum.add(res.discountAmount());
            taxSum = taxSum.add(res.totalTax());
            total = total.add(res.lineTotal());
        }

        quote.setSubtotal(subtotal);
        quote.setDiscountAmount(discountSum);
        quote.setTaxAmount(taxSum);
        quote.setTotalAmount(total);

        Quotation saved = quotationRepository.saveAndFlush(quote);
        SalesDtos.QuotationDto dto = toQuotationDto(saved);
        auditService.record("Quotation", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created quotation " + saved.getQuoteNo());
        return dto;
    }

    @Transactional(readOnly = true)
    public PageResponse<SalesDtos.SalesOrderDto> listOrders(String status, Pageable pageable) {
        Specification<SalesOrder> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (status != null && !status.isBlank()) {
            spec = spec.and((r, _, cb) -> cb.equal(r.get("status"), status.trim().toUpperCase()));
        }
        return PageResponse.from(orderRepository.findAll(spec, pageable).map(SalesOrderService::toOrderDto));
    }

    @Transactional(readOnly = true)
    public SalesDtos.SalesOrderDto getOrder(UUID id) {
        return toOrderDto(orderRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Sales order not found")));
    }

    @Transactional
    public SalesDtos.SalesOrderDto createOrder(SalesDtos.CreateSalesOrderRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
        Warehouse warehouse = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));
        PriceList priceList = request.priceListId() != null
                ? priceListRepository.findById(request.priceListId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Price list not found"))
                : null;
        Quotation quote = request.quotationId() != null
                ? quotationRepository.findById(request.quotationId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Quotation not found"))
                : null;
        boolean interState = GstCalculator.isInterState(tenant.getStateCode(), customer.getStateCode());

        SalesOrder order = new SalesOrder();
        order.setOrderNo("SO-" + request.orderDate().getYear() + "-"
                + String.format("%05d", orderRepository.countByTenantId(tenantId) + 1));
        order.setOrderDate(request.orderDate());
        order.setExpectedDispatchDate(request.expectedDispatchDate());
        order.setCustomer(customer);
        order.setQuotation(quote);
        order.setPriceList(priceList);
        order.setWarehouse(warehouse);
        order.setRemarks(request.remarks());

        BigDecimal subtotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal discountSum = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal taxSum = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal total = ScaleConstants.money(BigDecimal.ZERO);
        boolean discountOverrideNeeded = false;

        for (SalesDtos.SalesLineRequest lr : request.lines()) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found"));
            TaxRate taxRate = resolveTaxRate(sku, lr.taxRateId());
            BigDecimal rate = resolveRate(sku, priceList, lr.unitRate());
            BigDecimal discPct = ScaleConstants.percent(lr.discountPct() != null ? lr.discountPct() : BigDecimal.ZERO);
            if (discPct.compareTo(MAX_STANDARD_DISCOUNT_PCT) > 0) {
                discountOverrideNeeded = true;
            }
            var res = GstCalculator.computeLine(lr.packs(), rate, discPct, taxRate, interState);

            SalesOrderLine line = new SalesOrderLine();
            line.setTenantId(tenantId);
            line.setSalesOrder(order);
            line.setSku(sku);
            line.setOrderedPacks(lr.packs());
            line.setUnitRate(rate);
            line.setDiscountPct(discPct);
            line.setTaxRate(taxRate);
            line.setTaxableAmount(res.taxableAmount());
            line.setTaxAmount(res.totalTax());
            line.setLineTotal(res.lineTotal());
            order.getLines().add(line);

            subtotal = subtotal.add(res.grossAmount());
            discountSum = discountSum.add(res.discountAmount());
            taxSum = taxSum.add(res.totalTax());
            total = total.add(res.lineTotal());
        }

        order.setSubtotal(subtotal);
        order.setDiscountAmount(discountSum);
        order.setTaxAmount(taxSum);
        order.setTotalAmount(total);

        BigDecimal currentExposure = computeCustomerExposure(customer);
        boolean creditExceeded = customer.getCreditLimit().compareTo(BigDecimal.ZERO) > 0
                && currentExposure.add(total).compareTo(customer.getCreditLimit()) > 0;

        order.setCreditOverridePending(creditExceeded);
        order.setDiscountOverridePending(discountOverrideNeeded);
        order.setStatus(creditExceeded || discountOverrideNeeded ? "CREDIT_HOLD" : "CONFIRMED");

        if (quote != null) {
            quote.setStatus("CONVERTED");
            quotationRepository.save(quote);
        }

        SalesOrder saved = orderRepository.saveAndFlush(order);
        if (creditExceeded) {
            approvalService.recordPending(
                    ApprovalType.CREDIT_LIMIT_OVERRIDE, "SalesOrder", saved.getId(),
                    saved.getOrderNo() + ": exposure " + currentExposure.add(total)
                            + " exceeds credit limit " + customer.getCreditLimit());
        }
        if (discountOverrideNeeded) {
            approvalService.recordPending(
                    ApprovalType.DISCOUNT_OVERRIDE, "SalesOrder", saved.getId(),
                    saved.getOrderNo() + ": discount exceeds " + MAX_STANDARD_DISCOUNT_PCT + "%");
        }

        SalesDtos.SalesOrderDto dto = toOrderDto(saved);
        auditService.record("SalesOrder", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created sales order " + saved.getOrderNo() + " (" + saved.getStatus() + ")");
        return dto;
    }

    @Transactional
    public SalesDtos.SalesOrderDto approveCreditOverride(UUID orderId, String comments) {
        SalesOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Sales order not found"));
        order.setCreditOverridePending(false);
        order.setCreditOverrideApproved(true);
        order.setDiscountOverridePending(false);
        if ("CREDIT_HOLD".equals(order.getStatus()) || "DRAFT".equals(order.getStatus())) {
            order.setStatus("CONFIRMED");
        }
        approvalService.resolveForReference("SalesOrder", order.getId(), ApprovalStatus.APPROVED, comments);
        SalesOrder saved = orderRepository.saveAndFlush(order);
        SalesDtos.SalesOrderDto dto = toOrderDto(saved);
        auditService.record("SalesOrder", saved.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Approved credit/discount override on " + saved.getOrderNo());
        return dto;
    }

    public BigDecimal computeCustomerExposure(Customer customer) {
        BigDecimal invoiceDue = invoiceRepository.findByCustomerIdOrderByInvoiceDateAsc(customer.getId()).stream()
                .map(i -> i.getTotalAmount().subtract(i.getPaidAmount()).subtract(i.getCreditedAmount()).max(BigDecimal.ZERO))
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);
        BigDecimal unallocatedCredits = receiptRepository.findByCustomerIdOrderByReceiptDateAsc(customer.getId()).stream()
                .map(r -> r.getUnallocatedAmount())
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);
        return ScaleConstants.money(customer.getOpeningBalance().add(invoiceDue).subtract(unallocatedCredits));
    }

    private TaxRate resolveTaxRate(Sku sku, UUID requestedTaxRateId) {
        if (requestedTaxRateId != null) {
            return taxRateRepository.findById(requestedTaxRateId)
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tax rate not found"));
        }
        if (sku.getProduct().getTaxRate() != null) {
            return sku.getProduct().getTaxRate();
        }
        throw new DomainException.BusinessRuleViolationException("Tax rate is required for SKU " + sku.getCode());
    }

    private BigDecimal resolveRate(Sku sku, PriceList priceList, BigDecimal requestedRate) {
        if (requestedRate != null && requestedRate.compareTo(BigDecimal.ZERO) > 0) {
            return ScaleConstants.money(requestedRate);
        }
        if (priceList != null) {
            for (PriceListItem item : priceList.getItems()) {
                if (item.getSku().getId().equals(sku.getId())) {
                    return ScaleConstants.money(item.getUnitPrice());
                }
            }
        }
        return ScaleConstants.money(sku.getDefaultSellingPrice());
    }

    public static SalesDtos.QuotationDto toQuotationDto(Quotation q) {
        var lines = q.getLines().stream()
                .map(l -> new SalesDtos.QuotationLineDto(
                        l.getId(), l.getSku().getId(), l.getSku().getCode(), l.getSku().getName(),
                        l.getQuantityPacks(), l.getUnitRate(), l.getDiscountPct(),
                        l.getTaxRate().getId(), l.getTaxRate().getCode(),
                        l.getTaxableAmount(), l.getTaxAmount(), l.getLineTotal()))
                .toList();
        return new SalesDtos.QuotationDto(
                q.getId(), q.getQuoteNo(), q.getQuoteDate(), q.getValidUntil(),
                q.getCustomer().getId(), q.getCustomer().getCode(), q.getCustomer().getName(),
                q.getPriceList() != null ? q.getPriceList().getId() : null,
                q.getSubtotal(), q.getDiscountAmount(), q.getTaxAmount(), q.getTotalAmount(),
                q.getStatus(), q.getRemarks(), lines);
    }

    public static SalesDtos.SalesOrderDto toOrderDto(SalesOrder o) {
        var lines = o.getLines().stream()
                .map(l -> new SalesDtos.SalesOrderLineDto(
                        l.getId(), l.getSku().getId(), l.getSku().getCode(), l.getSku().getName(),
                        l.getOrderedPacks(), l.getDispatchedPacks(), l.getInvoicedPacks(),
                        l.getUnitRate(), l.getDiscountPct(),
                        l.getTaxRate().getId(), l.getTaxRate().getCode(),
                        l.getTaxableAmount(), l.getTaxAmount(), l.getLineTotal()))
                .toList();
        return new SalesDtos.SalesOrderDto(
                o.getId(), o.getOrderNo(), o.getOrderDate(), o.getExpectedDispatchDate(),
                o.getCustomer().getId(), o.getCustomer().getCode(), o.getCustomer().getName(),
                o.getWarehouse().getId(), o.getWarehouse().getCode(),
                o.getSubtotal(), o.getDiscountAmount(), o.getTaxAmount(), o.getTotalAmount(),
                o.isCreditOverridePending(), o.isCreditOverrideApproved(), o.isDiscountOverridePending(),
                o.getStatus(), o.getRemarks(), lines);
    }
}
