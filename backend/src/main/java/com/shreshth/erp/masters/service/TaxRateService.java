package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.TaxRate;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.TaxRateRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class TaxRateService {

    private final TaxRateRepository repository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public TaxRateService(TaxRateRepository repository, MasterMapper mapper, AuditService auditService) {
        this.repository = repository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.TaxRateDto> list(String search, Boolean active, Pageable pageable) {
        return PageResponse.from(repository.findAll(MasterSpecs.codeAndNameSearch(search, active), pageable).map(mapper::toDto));
    }

    @Transactional(readOnly = true)
    public MasterDtos.TaxRateDto get(UUID id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Transactional
    public MasterDtos.TaxRateDto create(MasterDtos.TaxRateRequest request) {
        validateGstSplit(request);
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (repository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Tax rate code already exists: " + code);
        }
        TaxRate entity = new TaxRate();
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        TaxRate saved = repository.save(entity);
        MasterDtos.TaxRateDto dto = mapper.toDto(saved);
        auditService.record("TaxRate", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created GST rate " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.TaxRateDto update(UUID id, MasterDtos.TaxRateRequest request) {
        validateGstSplit(request);
        TaxRate entity = findOrThrow(id);
        MasterDtos.TaxRateDto oldDto = mapper.toDto(entity);
        String code = request.code().trim().toUpperCase();
        if (!entity.getCode().equalsIgnoreCase(code)
                && repository.existsByTenantIdAndCodeIgnoreCase(entity.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("Tax rate code already exists: " + code);
        }
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        TaxRate saved = repository.save(entity);
        MasterDtos.TaxRateDto newDto = mapper.toDto(saved);
        auditService.record("TaxRate", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated GST rate " + code);
        return newDto;
    }

    @Transactional
    public void deactivate(UUID id) {
        TaxRate entity = findOrThrow(id);
        MasterDtos.TaxRateDto oldDto = mapper.toDto(entity);
        entity.setActive(false);
        TaxRate saved = repository.save(entity);
        auditService.record("TaxRate", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, mapper.toDto(saved),
                "Deactivated GST rate " + saved.getCode());
    }

    private void validateGstSplit(MasterDtos.TaxRateRequest req) {
        BigDecimal sum = ScaleConstants.percent(req.cgstPercent()).add(ScaleConstants.percent(req.sgstPercent()));
        if (sum.compareTo(ScaleConstants.percent(req.igstPercent())) != 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "CGST + SGST must equal IGST");
        }
    }

    private TaxRate findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tax rate not found"));
    }
}
