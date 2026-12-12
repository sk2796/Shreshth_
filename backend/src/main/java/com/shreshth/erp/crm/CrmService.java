package com.shreshth.erp.crm;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Customer;
import com.shreshth.erp.masters.entity.CustomerCategory;
import com.shreshth.erp.masters.repository.CustomerRepository;
import com.shreshth.erp.sales.repository.SalesInvoiceRepository;
import com.shreshth.erp.sales.repository.SalesOrderRepository;
import com.shreshth.erp.sales.service.SalesInvoiceService;
import com.shreshth.erp.sales.service.SalesOrderService;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class CrmService {

    private final CrmLeadRepository leadRepository;
    private final CrmInteractionRepository interactionRepository;
    private final CustomerRepository customerRepository;
    private final SalesOrderRepository salesOrderRepository;
    private final SalesInvoiceRepository salesInvoiceRepository;
    private final SalesOrderService salesOrderService;
    private final AuditService auditService;

    public CrmService(
            CrmLeadRepository leadRepository,
            CrmInteractionRepository interactionRepository,
            CustomerRepository customerRepository,
            SalesOrderRepository salesOrderRepository,
            SalesInvoiceRepository salesInvoiceRepository,
            SalesOrderService salesOrderService,
            AuditService auditService
    ) {
        this.leadRepository = leadRepository;
        this.interactionRepository = interactionRepository;
        this.customerRepository = customerRepository;
        this.salesOrderRepository = salesOrderRepository;
        this.salesInvoiceRepository = salesInvoiceRepository;
        this.salesOrderService = salesOrderService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<CrmDtos.LeadDto> listLeads(LeadStage stage, Pageable pageable) {
        Specification<CrmLead> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (stage != null) {
            spec = spec.and((r, _, cb) -> cb.equal(r.get("stage"), stage));
        }
        return PageResponse.from(leadRepository.findAll(spec, pageable).map(CrmService::toLeadDto));
    }

    @Transactional(readOnly = true)
    public CrmDtos.LeadDto getLead(UUID id) {
        return toLeadDto(findLeadOrThrow(id));
    }

    @Transactional
    public CrmDtos.LeadDto createLead(CrmDtos.CreateLeadRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        CrmLead lead = new CrmLead();
        lead.setLeadCode("LEAD-" + LocalDate.now().getYear() + "-"
                + String.format("%05d", leadRepository.countByTenantId(tenantId) + 1));
        lead.setCompanyName(request.companyName().trim());
        lead.setContactPerson(request.contactPerson().trim());
        lead.setPhone(request.phone().trim());
        lead.setEmail(request.email());
        lead.setCity(request.city());
        lead.setTerritory(request.territory());
        lead.setStateCode(request.stateCode());
        lead.setGstin(request.gstin());
        lead.setSource(request.source());
        lead.setStage(LeadStage.NEW);
        lead.setExpectedMonthlyKg(request.expectedMonthlyKg() != null ? request.expectedMonthlyKg() : BigDecimal.ZERO);
        lead.setExpectedMonthlyValue(request.expectedMonthlyValue() != null ? request.expectedMonthlyValue() : BigDecimal.ZERO);
        lead.setOwnerUsername(auth != null ? auth.getName() : "system");
        lead.setNextFollowUpDate(request.nextFollowUpDate());
        lead.setNotes(request.notes());

        CrmLead saved = leadRepository.saveAndFlush(lead);
        CrmDtos.LeadDto dto = toLeadDto(saved);
        auditService.record("CrmLead", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created CRM lead " + saved.getLeadCode());
        return dto;
    }

    @Transactional
    public CrmDtos.LeadDto updateStage(UUID id, CrmDtos.UpdateStageRequest request) {
        CrmLead lead = findLeadOrThrow(id);
        LeadStage prev = lead.getStage();
        lead.setStage(request.stage());
        if (request.notes() != null && !request.notes().isBlank()) {
            lead.setNotes(request.notes().trim());
        }
        CrmLead saved = leadRepository.saveAndFlush(lead);
        CrmDtos.LeadDto dto = toLeadDto(saved);
        auditService.record("CrmLead", saved.getId().toString(), AuditAction.STATUS_CHANGE,
                prev.name(), saved.getStage().name(), "Moved lead stage to " + saved.getStage());
        return dto;
    }

    @Transactional
    public CrmDtos.LeadDto convertToCustomer(UUID leadId, CrmDtos.ConvertLeadRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        CrmLead lead = findLeadOrThrow(leadId);
        if (lead.getConvertedCustomer() != null) {
            throw new DomainException.BusinessRuleViolationException("Lead is already converted to customer " + lead.getConvertedCustomer().getCode());
        }

        String code = request != null && request.customerCode() != null && !request.customerCode().isBlank()
                ? request.customerCode().trim().toUpperCase()
                : "CUST-" + String.format("%05d", customerRepository.count() + 1);
        if (customerRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Customer code already exists: " + code);
        }

        Customer customer = new Customer();
        customer.setTenantId(tenantId);
        customer.setCode(code);
        customer.setName(lead.getCompanyName());
        customer.setTradeName(lead.getCompanyName());
        customer.setCustomerCategory(request != null && request.customerCategory() != null
                ? request.customerCategory() : CustomerCategory.WHOLESALE);
        customer.setTerritory(lead.getTerritory() != null ? lead.getTerritory() : lead.getCity());
        customer.setGstin(lead.getGstin());
        customer.setStateCode(lead.getStateCode());
        customer.setPhone(lead.getPhone());
        customer.setEmail(lead.getEmail());
        customer.setBillingAddress(lead.getCity());
        customer.setShippingAddress(lead.getCity());
        customer.setCreditLimit(request != null && request.creditLimit() != null
                ? request.creditLimit() : new BigDecimal("100000.00"));
        customer.setPaymentTermsDays(request != null && request.paymentTermsDays() > 0
                ? request.paymentTermsDays() : 15);
        customer.setOpeningBalance(ScaleConstants.money(BigDecimal.ZERO));
        customer.setActive(true);
        Customer savedCust = customerRepository.saveAndFlush(customer);

        lead.setStage(LeadStage.WON);
        lead.setConvertedCustomer(savedCust);
        lead.setConvertedAt(Instant.now());
        CrmLead savedLead = leadRepository.saveAndFlush(lead);

        // Attach prior lead interactions to the converted customer for 360-degree continuity
        for (CrmInteraction interaction : interactionRepository.findByLeadIdOrderByInteractionDateDesc(lead.getId())) {
            if (interaction.getCustomer() == null) {
                interaction.setCustomer(savedCust);
                interactionRepository.save(interaction);
            }
        }

        CrmDtos.LeadDto dto = toLeadDto(savedLead);
        auditService.record("CrmLead", savedLead.getId().toString(), AuditAction.STATUS_CHANGE, null, dto,
                "Converted lead " + savedLead.getLeadCode() + " to Customer " + savedCust.getCode());
        return dto;
    }

    @Transactional(readOnly = true)
    public PageResponse<CrmDtos.InteractionDto> listInteractions(Pageable pageable) {
        return PageResponse.from(interactionRepository.findAll(pageable).map(CrmService::toInteractionDto));
    }

    @Transactional
    public CrmDtos.InteractionDto logInteraction(CrmDtos.CreateInteractionRequest request) {
        if (request.leadId() == null && request.customerId() == null) {
            throw new DomainException.BusinessRuleViolationException("Either leadId or customerId is required");
        }
        CrmLead lead = request.leadId() != null ? findLeadOrThrow(request.leadId()) : null;
        Customer customer = request.customerId() != null
                ? customerRepository.findById(request.customerId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"))
                : null;
        if (customer == null && lead != null && lead.getConvertedCustomer() != null) {
            customer = lead.getConvertedCustomer();
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        CrmInteraction interaction = new CrmInteraction();
        interaction.setLead(lead);
        interaction.setCustomer(customer);
        interaction.setInteractionType(request.interactionType());
        interaction.setInteractionDate(request.interactionDate());
        interaction.setSummary(request.summary().trim());
        interaction.setOutcome(request.outcome());
        interaction.setNextFollowUpDate(request.nextFollowUpDate());
        interaction.setLoggedBy(auth != null ? auth.getName() : "system");

        if (lead != null && request.nextFollowUpDate() != null) {
            lead.setNextFollowUpDate(request.nextFollowUpDate());
            leadRepository.save(lead);
        }

        CrmInteraction saved = interactionRepository.saveAndFlush(interaction);
        return toInteractionDto(saved);
    }

    @Transactional(readOnly = true)
    public List<CrmDtos.FollowUpDto> listFollowUps() {
        LocalDate today = LocalDate.now();
        List<CrmDtos.FollowUpDto> list = new ArrayList<>();

        for (CrmLead l : leadRepository.findByNextFollowUpDateIsNotNullOrderByNextFollowUpDateAsc()) {
            if (l.getStage() == LeadStage.WON || l.getStage() == LeadStage.LOST) {
                continue;
            }
            list.add(new CrmDtos.FollowUpDto(
                    "LEAD", l.getId(), l.getCompanyName() + " (" + l.getContactPerson() + ")",
                    l.getPhone(), l.getStage().name(), l.getNextFollowUpDate(),
                    l.getNextFollowUpDate().isBefore(today), l.getNotes() != null ? l.getNotes() : l.getLeadCode()));
        }

        for (CrmInteraction i : interactionRepository.findAll()) {
            if (i.getNextFollowUpDate() != null && i.getCustomer() != null && i.getLead() == null) {
                list.add(new CrmDtos.FollowUpDto(
                        "CUSTOMER", i.getCustomer().getId(), i.getCustomer().getName(),
                        i.getCustomer().getPhone(), i.getCustomer().getCustomerCategory().name(),
                        i.getNextFollowUpDate(), i.getNextFollowUpDate().isBefore(today), i.getSummary()));
            }
        }

        list.sort(Comparator.comparing(CrmDtos.FollowUpDto::followUpDate));
        return list;
    }

    @Transactional(readOnly = true)
    public CrmDtos.Customer360Dto getCustomer360(UUID customerId) {
        Customer c = customerRepository.findById(customerId)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
        var interactions = interactionRepository.findByCustomerIdOrderByInteractionDateDesc(customerId)
                .stream().map(CrmService::toInteractionDto).toList();
        var orders = salesOrderRepository.findByCustomerIdOrderByOrderDateDesc(customerId)
                .stream().limit(15).map(SalesOrderService::toOrderDto).toList();
        var invoices = salesInvoiceRepository.findByCustomerIdOrderByInvoiceDateAsc(customerId)
                .stream().map(SalesInvoiceService::toDto).toList();
        BigDecimal outstanding = salesOrderService.computeCustomerExposure(c);

        return new CrmDtos.Customer360Dto(
                c.getId(), c.getCode(), c.getName(), c.getCustomerCategory(),
                c.getCreditLimit(), outstanding, interactions, orders, invoices);
    }

    private CrmLead findLeadOrThrow(UUID id) {
        return leadRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("CRM lead not found"));
    }

    public static CrmDtos.LeadDto toLeadDto(CrmLead l) {
        return new CrmDtos.LeadDto(
                l.getId(), l.getLeadCode(), l.getCompanyName(), l.getContactPerson(),
                l.getPhone(), l.getEmail(), l.getCity(), l.getTerritory(), l.getStateCode(), l.getGstin(),
                l.getSource(), l.getStage(), l.getExpectedMonthlyKg(), l.getExpectedMonthlyValue(),
                l.getOwnerUsername(), l.getNextFollowUpDate(),
                l.getConvertedCustomer() != null ? l.getConvertedCustomer().getId() : null,
                l.getConvertedCustomer() != null ? l.getConvertedCustomer().getCode() : null,
                l.getConvertedAt(), l.getNotes());
    }

    public static CrmDtos.InteractionDto toInteractionDto(CrmInteraction i) {
        return new CrmDtos.InteractionDto(
                i.getId(),
                i.getLead() != null ? i.getLead().getId() : null,
                i.getLead() != null ? i.getLead().getLeadCode() : null,
                i.getCustomer() != null ? i.getCustomer().getId() : null,
                i.getCustomer() != null ? i.getCustomer().getName() : null,
                i.getInteractionType(), i.getInteractionDate(), i.getSummary(),
                i.getOutcome(), i.getNextFollowUpDate(), i.getLoggedBy());
    }
}
