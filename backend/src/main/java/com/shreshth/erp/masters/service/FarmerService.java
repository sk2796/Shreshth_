package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class FarmerService {

    private final FarmerRepository repository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public FarmerService(FarmerRepository repository, MasterMapper mapper, AuditService auditService) {
        this.repository = repository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.FarmerDto> list(String search, Boolean active, Pageable pageable) {
        Specification<Farmer> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, _, cb) -> cb.or(
                    cb.like(cb.lower(root.get("code")), like),
                    cb.like(cb.lower(root.get("name")), like),
                    cb.like(cb.lower(root.get("phone")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("village"), "")), like)
            ));
        }
        if (active != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("active"), active));
        }
        return PageResponse.from(repository.findAll(spec, pageable).map(mapper::toDto));
    }

    @Transactional(readOnly = true)
    public MasterDtos.FarmerDto get(UUID id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Transactional
    public MasterDtos.FarmerDto create(MasterDtos.FarmerRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (repository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Farmer code already exists: " + code);
        }
        if (repository.existsByTenantIdAndPhone(tenantId, request.phone().trim())) {
            throw new DomainException.DuplicateResourceException("Farmer phone number already exists: " + request.phone().trim());
        }
        Farmer entity = new Farmer();
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        Farmer saved = repository.save(entity);
        MasterDtos.FarmerDto dto = mapper.toDto(saved);
        auditService.record("Farmer", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created farmer " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.FarmerDto update(UUID id, MasterDtos.FarmerRequest request) {
        Farmer entity = findOrThrow(id);
        MasterDtos.FarmerDto oldDto = mapper.toDto(entity);
        String code = request.code().trim().toUpperCase();
        if (!entity.getCode().equalsIgnoreCase(code)
                && repository.existsByTenantIdAndCodeIgnoreCase(entity.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("Farmer code already exists: " + code);
        }
        if (repository.existsByTenantIdAndPhoneAndIdNot(entity.getTenantId(), request.phone().trim(), id)) {
            throw new DomainException.DuplicateResourceException("Farmer phone number already exists: " + request.phone().trim());
        }
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        Farmer saved = repository.save(entity);
        MasterDtos.FarmerDto newDto = mapper.toDto(saved);
        auditService.record("Farmer", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated farmer " + code);
        return newDto;
    }

    @Transactional
    public void deactivate(UUID id) {
        Farmer entity = findOrThrow(id);
        MasterDtos.FarmerDto oldDto = mapper.toDto(entity);
        entity.setActive(false);
        Farmer saved = repository.save(entity);
        auditService.record("Farmer", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, mapper.toDto(saved),
                "Deactivated farmer " + saved.getCode());
    }

    private Farmer findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Farmer not found"));
    }
}
