package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class WarehouseService {

    private final WarehouseRepository repository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public WarehouseService(WarehouseRepository repository, MasterMapper mapper, AuditService auditService) {
        this.repository = repository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.WarehouseDto> list(String search, WarehouseType type, Boolean active, Pageable pageable) {
        Specification<Warehouse> spec = MasterSpecs.codeAndNameSearch(search, active);
        if (type != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("warehouseType"), type));
        }
        return PageResponse.from(repository.findAll(spec, pageable).map(mapper::toDto));
    }

    @Transactional(readOnly = true)
    public MasterDtos.WarehouseDto get(UUID id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Transactional
    public MasterDtos.WarehouseDto create(MasterDtos.WarehouseRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (repository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Warehouse code already exists: " + code);
        }
        Warehouse entity = new Warehouse();
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        Warehouse saved = repository.save(entity);
        MasterDtos.WarehouseDto dto = mapper.toDto(saved);
        auditService.record("Warehouse", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created warehouse " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.WarehouseDto update(UUID id, MasterDtos.WarehouseRequest request) {
        Warehouse entity = findOrThrow(id);
        MasterDtos.WarehouseDto oldDto = mapper.toDto(entity);
        String code = request.code().trim().toUpperCase();
        if (!entity.getCode().equalsIgnoreCase(code)
                && repository.existsByTenantIdAndCodeIgnoreCase(entity.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("Warehouse code already exists: " + code);
        }
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        Warehouse saved = repository.save(entity);
        MasterDtos.WarehouseDto newDto = mapper.toDto(saved);
        auditService.record("Warehouse", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated warehouse " + code);
        return newDto;
    }

    @Transactional
    public void deactivate(UUID id) {
        Warehouse entity = findOrThrow(id);
        MasterDtos.WarehouseDto oldDto = mapper.toDto(entity);
        entity.setActive(false);
        Warehouse saved = repository.save(entity);
        auditService.record("Warehouse", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, mapper.toDto(saved),
                "Deactivated warehouse " + saved.getCode());
    }

    private Warehouse findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));
    }
}
