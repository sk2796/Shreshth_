package com.shreshth.erp.sales.service;

import com.shreshth.erp.accounting.*;
import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Customer;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.TaxRate;
import com.shreshth.erp.masters.repository.CustomerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.TaxRateRepository;
import com.shreshth.erp.sales.dto.SalesDtos;
import com.shreshth.erp.sales.entity.*;
import com.shreshth.erp.sales.repository.DeliveryChallanRepository;
import com.shreshth.erp.sales.repository.SalesInvoiceRepository;
import com.shreshth.erp.sales.repository.SalesOrderRepository;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantContext;
import com.shreshth.erp.tenant.TenantRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SalesInvoiceService {

    private final SalesInvoiceRepository invoiceRepository;
    private final SalesOrderRepository orderRepository;
    private final DeliveryChallanRepository challanRepository;
    private final CustomerRepository customerRepository;
    private final SkuRepository skuRepository;
    private final TaxRateRepository taxRateRepository;
    private final TenantRepository tenantRepository;
    private final TaxTransactionRepository taxTransactionRepository;
    private final SalesOrderService salesOrderService;
    private final AccountingService accountingService;
    private final AccountingSeedService accountingSeedService;
    private final AuditService auditService;

    public SalesInvoiceService(
            SalesInvoiceRepository invoiceRepository,
            SalesOrderRepository orderRepository,
            DeliveryChallanRepository challanRepository,
            CustomerRepository customerRepository,
            SkuRepository skuRepository,
            TaxRateRepository taxRateRepository,
            TenantRepository tenantRepository,
            TaxTransactionRepository taxTransactionRepository,
            SalesOrderService salesOrderService,
            AccountingService accountingService,
            AccountingSeedService accountingSeedService,
            AuditService auditService
    ) {
        this.invoiceRepository = invoiceRepository;
        this.orderRepository = orderRepository;
        this.challanRepository = challanRepository;
        this.customerRepository = customerRepository;
        this.skuRepository = skuRepository;
        this.taxRateRepository = taxRateRepository;
        this.tenantRepository = tenantRepository;
        this.taxTransactionRepository = taxTransactionRepository;
        this.salesOrderService = salesOrderService;
        this.accountingService = accountingService;
        this.accountingSeedService = accountingSeedService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SalesDtos.SalesInvoiceDto> list(Pageable pageable) {
        return PageResponse.from(invoiceRepository.findAll(pageable).map(SalesInvoiceService::toDto));
    }

    @Transactional(readOnly = true)
    public SalesInvoice getEntity(UUID id) {
        return invoiceRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Sales invoice not found"));
    }

    @Transactional
    public SalesDtos.SalesInvoiceDto createAndPost(SalesDtos.CreateSalesInvoiceRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tenant not found"));
        Customer customer = customerRepository.findById(request.customerId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
        SalesOrder salesOrder = request.salesOrderId() != null
                ? orderRepository.findById(request.salesOrderId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Sales order not found"))
                : null;
        DeliveryChallan challan = request.challanId() != null
                ? challanRepository.findById(request.challanId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Delivery challan not found"))
                : null;
        if (salesOrder == null && challan != null && challan.getSalesOrder() != null) {
            salesOrder = challan.getSalesOrder();
        }

        List<SalesDtos.SalesInvoiceLineRequest> lineRequests = resolveInvoiceLines(request, challan, salesOrder);
        if (lineRequests.isEmpty()) {
            throw new DomainException.BusinessRuleViolationException("Sales invoice must have at least one line");
        }

        boolean interState = GstCalculator.isInterState(tenant.getStateCode(), customer.getStateCode());
        LocalDate dueDate = request.dueDate() != null
                ? request.dueDate()
                : request.invoiceDate().plusDays(Math.max(0, customer.getPaymentTermsDays()));

        SalesInvoice inv = new SalesInvoice();
        inv.setInvoiceNo("INV-" + request.invoiceDate().getYear() + "-"
                + String.format("%05d", invoiceRepository.countByTenantId(tenantId) + 1));
        inv.setInvoiceDate(request.invoiceDate());
        inv.setDueDate(dueDate);
        inv.setCustomer(customer);
        inv.setSalesOrder(salesOrder);
        inv.setChallan(challan);
        inv.setInterState(interState);
        inv.setPlaceOfSupply(customer.getStateCode() != null ? customer.getStateCode() : tenant.getStateCode());
        inv.setRemarks(request.remarks());

        BigDecimal subtotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal discountTotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal taxableTotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal cgstTotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal sgstTotal = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal igstTotal = ScaleConstants.money(BigDecimal.ZERO);

        for (SalesDtos.SalesInvoiceLineRequest lr : lineRequests) {
            Sku sku = skuRepository.findById(lr.skuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found"));
            TaxRate taxRate = lr.taxRateId() != null
                    ? taxRateRepository.findById(lr.taxRateId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tax rate not found"))
                    : sku.getProduct().getTaxRate();
            if (taxRate == null) {
                throw new DomainException.BusinessRuleViolationException("Tax rate missing for SKU " + sku.getCode());
            }

            BigDecimal unitRate = lr.unitRate() != null && lr.unitRate().compareTo(BigDecimal.ZERO) > 0
                    ? ScaleConstants.money(lr.unitRate())
                    : ScaleConstants.money(sku.getDefaultSellingPrice());
            BigDecimal discPct = lr.discountPct() != null ? lr.discountPct() : BigDecimal.ZERO;
            var res = GstCalculator.computeLine(lr.packs(), unitRate, discPct, taxRate, interState);

            SalesInvoiceLine line = new SalesInvoiceLine();
            line.setTenantId(tenantId);
            line.setInvoice(inv);
            line.setSku(sku);
            line.setBatchNumber(lr.batchNumber());
            line.setHsnCode(taxRate.getHsnCode() != null ? taxRate.getHsnCode() : sku.getProduct().getHsnCode());
            line.setPacks(lr.packs());
            line.setWeightKg(ScaleConstants.weight(sku.getPackWeightKg().multiply(BigDecimal.valueOf(lr.packs()))));
            line.setUnitRate(unitRate);
            line.setDiscountPct(discPct);
            line.setDiscountAmount(res.discountAmount());
            line.setTaxableAmount(res.taxableAmount());
            line.setTaxRate(taxRate);
            line.setCgstAmount(res.cgstAmount());
            line.setSgstAmount(res.sgstAmount());
            line.setIgstAmount(res.igstAmount());
            line.setLineTotal(res.lineTotal());
            inv.getLines().add(line);

            subtotal = subtotal.add(res.grossAmount());
            discountTotal = discountTotal.add(res.discountAmount());
            taxableTotal = taxableTotal.add(res.taxableAmount());
            cgstTotal = cgstTotal.add(res.cgstAmount());
            sgstTotal = sgstTotal.add(res.sgstAmount());
            igstTotal = igstTotal.add(res.igstAmount());
        }

        BigDecimal grandTotal = ScaleConstants.money(taxableTotal.add(cgstTotal).add(sgstTotal).add(igstTotal));
        boolean allowCreditBypass = salesOrder != null && salesOrder.isCreditOverrideApproved();
        if (!allowCreditBypass && customer.getCreditLimit().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal exposure = salesOrderService.computeCustomerExposure(customer);
            if (exposure.add(grandTotal).compareTo(customer.getCreditLimit()) > 0) {
                throw new DomainException.BusinessRuleViolationException(
                        "Customer credit limit (" + customer.getCreditLimit()
                                + ") exceeded. Approve credit limit override on Sales Order first.");
            }
        }

        inv.setSubtotal(subtotal);
        inv.setDiscountAmount(discountTotal);
        inv.setTaxableAmount(taxableTotal);
        inv.setCgstAmount(cgstTotal);
        inv.setSgstAmount(sgstTotal);
        inv.setIgstAmount(igstTotal);
        inv.setTotalAmount(grandTotal);
        inv.setStatus("POSTED");

        SalesInvoice saved = invoiceRepository.saveAndFlush(inv);

        var arAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.CUSTOMER_RECEIVABLE);
        var revAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.SALES_REVENUE);
        var outGstAcc = accountingSeedService.requireSystemAccount(SystemAccountRole.OUTPUT_GST);
        BigDecimal totalGst = ScaleConstants.money(cgstTotal.add(sgstTotal).add(igstTotal));

        List<AccountingDtos.JournalLineCommand> jLines = new ArrayList<>();
        jLines.add(new AccountingDtos.JournalLineCommand(arAcc.getId(), "CUSTOMER", customer.getId(),
                grandTotal, BigDecimal.ZERO, "Sales invoice " + saved.getInvoiceNo()));
        jLines.add(new AccountingDtos.JournalLineCommand(revAcc.getId(), null, null,
                BigDecimal.ZERO, taxableTotal, "Sales revenue " + saved.getInvoiceNo()));
        if (totalGst.compareTo(BigDecimal.ZERO) > 0) {
            jLines.add(new AccountingDtos.JournalLineCommand(outGstAcc.getId(), null, null,
                    BigDecimal.ZERO, totalGst, "Output GST on " + saved.getInvoiceNo()));
        }
        JournalEntry je = accountingService.postJournal(
                request.invoiceDate(), "SALES_INVOICE", saved.getId(),
                "GST Sales Invoice " + saved.getInvoiceNo() + " (" + customer.getName() + ")", jLines);
        saved.setJournalEntryId(je.getId());
        saved = invoiceRepository.saveAndFlush(saved);

        for (SalesInvoiceLine line : saved.getLines()) {
            TaxTransaction tt = new TaxTransaction();
            tt.setTenantId(tenantId);
            tt.setJournalEntry(je);
            tt.setTaxDirection("OUTPUT");
            tt.setSourceType("SalesInvoice");
            tt.setSourceId(saved.getId());
            tt.setTxDate(saved.getInvoiceDate());
            tt.setHsnCode(line.getHsnCode());
            tt.setTaxableAmount(line.getTaxableAmount());
            tt.setCgstAmount(line.getCgstAmount());
            tt.setSgstAmount(line.getSgstAmount());
            tt.setIgstAmount(line.getIgstAmount());
            taxTransactionRepository.save(tt);
        }

        if (challan != null) {
            challan.setStatus("INVOICED");
            challanRepository.save(challan);
        }
        if (salesOrder != null) {
            for (SalesInvoiceLine invLine : saved.getLines()) {
                salesOrder.getLines().stream()
                        .filter(sl -> sl.getSku().getId().equals(invLine.getSku().getId()))
                        .findFirst()
                        .ifPresent(sl -> sl.setInvoicedPacks(sl.getInvoicedPacks() + invLine.getPacks()));
            }
            salesOrder.setStatus("INVOICED");
            orderRepository.save(salesOrder);
        }

        SalesDtos.SalesInvoiceDto dto = toDto(saved);
        auditService.record("SalesInvoice", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Posted GST Sales Invoice " + saved.getInvoiceNo() + " total=" + grandTotal);
        return dto;
    }

    private List<SalesDtos.SalesInvoiceLineRequest> resolveInvoiceLines(
            SalesDtos.CreateSalesInvoiceRequest request, DeliveryChallan challan, SalesOrder salesOrder
    ) {
        if (request.lines() != null && !request.lines().isEmpty()) {
            return request.lines();
        }
        if (challan != null) {
            return challan.getLines().stream().map(cl -> {
                SalesOrderLine soLine = cl.getSalesOrderLine();
                return new SalesDtos.SalesInvoiceLineRequest(
                        cl.getSku().getId(),
                        cl.getBatch().getBatchNumber(),
                        cl.getDispatchedPacks(),
                        soLine != null ? soLine.getUnitRate() : cl.getSku().getDefaultSellingPrice(),
                        soLine != null ? soLine.getDiscountPct() : BigDecimal.ZERO,
                        soLine != null ? soLine.getTaxRate().getId() : null
                );
            }).toList();
        }
        if (salesOrder != null) {
            return salesOrder.getLines().stream()
                    .map(sl -> new SalesDtos.SalesInvoiceLineRequest(
                            sl.getSku().getId(), null, sl.getOrderedPacks(),
                            sl.getUnitRate(), sl.getDiscountPct(), sl.getTaxRate().getId()))
                    .toList();
        }
        return List.of();
    }

    public static SalesDtos.SalesInvoiceDto toDto(SalesInvoice i) {
        var lines = i.getLines().stream()
                .map(l -> new SalesDtos.SalesInvoiceLineDto(
                        l.getId(), l.getSku().getId(), l.getSku().getCode(), l.getSku().getName(),
                        l.getBatchNumber(), l.getHsnCode(), l.getPacks(), l.getWeightKg(),
                        l.getUnitRate(), l.getDiscountPct(), l.getDiscountAmount(), l.getTaxableAmount(),
                        l.getTaxRate().getId(), l.getTaxRate().getCode(),
                        l.getCgstAmount(), l.getSgstAmount(), l.getIgstAmount(), l.getLineTotal()))
                .toList();
        BigDecimal outstanding = ScaleConstants.money(
                i.getTotalAmount().subtract(i.getPaidAmount()).subtract(i.getCreditedAmount()).max(BigDecimal.ZERO));
        return new SalesDtos.SalesInvoiceDto(
                i.getId(), i.getInvoiceNo(), i.getInvoiceDate(), i.getDueDate(),
                i.getCustomer().getId(), i.getCustomer().getCode(), i.getCustomer().getName(), i.getCustomer().getGstin(),
                i.getSalesOrder() != null ? i.getSalesOrder().getId() : null,
                i.getChallan() != null ? i.getChallan().getId() : null,
                i.getChallan() != null ? i.getChallan().getChallanNo() : null,
                i.isInterState(), i.getPlaceOfSupply(),
                i.getSubtotal(), i.getDiscountAmount(), i.getTaxableAmount(),
                i.getCgstAmount(), i.getSgstAmount(), i.getIgstAmount(),
                i.getRoundOff(), i.getTotalAmount(), i.getPaidAmount(), i.getCreditedAmount(),
                outstanding, i.getStatus(), i.getRemarks(), lines);
    }
}
