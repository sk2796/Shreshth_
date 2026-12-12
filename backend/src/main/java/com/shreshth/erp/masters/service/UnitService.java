package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.Unit;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.UnitRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UnitService {

    private final UnitRepository repository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public UnitService(UnitRepository repository, MasterMapper mapper, AuditService auditService) {
        this.repository = repository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.UnitDto> list(String search, Boolean active, Pageable pageable) {
        return PageResponse.from(repository.findAll(MasterSpecs.codeAndNameSearch(search, active), pageable).map(mapper::toDto));
    }

    @Transactional(readOnly = true)
    public MasterDtos.UnitDto get(UUID id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Transactional
    public MasterDtos.UnitDto create(MasterDtos.UnitRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (repository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Unit code already exists: " + code);
        }
        Unit entity = new Unit();
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        Unit saved = repository.save(entity);
        MasterDtos.UnitDto dto = mapper.toDto(saved);
        auditService.record("Unit", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created unit " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.UnitDto update(UUID id, MasterDtos.UnitRequest request) {
        Unit entity = findOrThrow(id);
        MasterDtos.UnitDto oldDto = mapper.toDto(entity);
        String code = request.code().trim().toUpperCase();
        if (!entity.getCode().equalsIgnoreCase(code)
                && repository.existsByTenantIdAndCodeIgnoreCase(entity.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("Unit code already exists: " + code);
        }
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        Unit saved = repository.save(entity);
        MasterDtos.UnitDto newDto = mapper.toDto(saved);
        auditService.record("Unit", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated unit " + code);
        return newDto;
    }

    @Transactional
    public void deactivate(UUID id) {
        Unit entity = findOrThrow(id);
        MasterDtos.UnitDto oldDto = mapper.toDto(entity);
        entity.setActive(false);
        Unit saved = repository.save(entity);
        auditService.record("Unit", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, mapper.toDto(saved),
                "Deactivated unit " + saved.getCode());
    }

    private Unit findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Unit not found"));
    }
}
