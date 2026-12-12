package com.shreshth.erp.crm;

import com.shreshth.erp.common.PageResponse;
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
@RequestMapping("/api/v1/crm")
@Tag(name = "CRM - Leads, Pipeline & Follow-Ups", description = "Leads pipeline, lead-to-customer conversion, interaction logging, follow-up reminders, and Customer 360")
public class CrmController {

    private final CrmService service;

    public CrmController(CrmService service) {
        this.service = service;
    }

    @GetMapping("/leads")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CrmDtos.LeadDto> listLeads(
            @RequestParam(required = false) LeadStage stage,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.listLeads(stage, pageable);
    }

    @GetMapping("/leads/{id}")
    @PreAuthorize("isAuthenticated()")
    public CrmDtos.LeadDto getLead(@PathVariable UUID id) {
        return service.getLead(id);
    }

    @PostMapping("/leads")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES')")
    public CrmDtos.LeadDto createLead(@Valid @RequestBody CrmDtos.CreateLeadRequest request) {
        return service.createLead(request);
    }

    @PostMapping("/leads/{id}/stage")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES')")
    public CrmDtos.LeadDto updateStage(
            @PathVariable UUID id,
            @Valid @RequestBody CrmDtos.UpdateStageRequest request
    ) {
        return service.updateStage(id, request);
    }

    @PostMapping("/leads/{id}/convert")
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES')")
    public CrmDtos.LeadDto convertLead(
            @PathVariable UUID id,
            @RequestBody(required = false) CrmDtos.ConvertLeadRequest request
    ) {
        return service.convertToCustomer(id, request);
    }

    @GetMapping("/interactions")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CrmDtos.InteractionDto> listInteractions(
            @PageableDefault(size = 50, sort = "interactionDate", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.listInteractions(pageable);
    }

    @PostMapping("/interactions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'SALES', 'ACCOUNTS')")
    public CrmDtos.InteractionDto logInteraction(@Valid @RequestBody CrmDtos.CreateInteractionRequest request) {
        return service.logInteraction(request);
    }

    @GetMapping("/follow-ups")
    @PreAuthorize("isAuthenticated()")
    public List<CrmDtos.FollowUpDto> followUps() {
        return service.listFollowUps();
    }

    @GetMapping("/customers/{customerId}/360")
    @PreAuthorize("isAuthenticated()")
    public CrmDtos.Customer360Dto customer360(@PathVariable UUID customerId) {
        return service.getCustomer360(customerId);
    }
}
