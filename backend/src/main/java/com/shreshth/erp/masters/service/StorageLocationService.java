package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.StorageLocation;
import com.shreshth.erp.masters.entity.Warehouse;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.StorageLocationRepository;
import com.shreshth.erp.masters.repository.WarehouseRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class StorageLocationService {

    private final StorageLocationRepository repository;
    private final WarehouseRepository warehouseRepository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public StorageLocationService(
            StorageLocationRepository repository,
            WarehouseRepository warehouseRepository,
            MasterMapper mapper,
            AuditService auditService
    ) {
        this.repository = repository;
        this.warehouseRepository = warehouseRepository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.StorageLocationDto> list(UUID warehouseId, String search, Pageable pageable) {
        Specification<StorageLocation> spec = MasterSpecs.codeAndNameSearch(search, null);
        if (warehouseId != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("warehouse").get("id"), warehouseId));
        }
        return PageResponse.from(repository.findAll(spec, pageable).map(mapper::toDto));
    }

    @Transactional
    public MasterDtos.StorageLocationDto create(MasterDtos.StorageLocationRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        Warehouse wh = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));
        if (repository.existsByTenantIdAndWarehouseIdAndCodeIgnoreCase(tenantId, wh.getId(), code)) {
            throw new DomainException.DuplicateResourceException("Location code already exists in warehouse: " + code);
        }
        StorageLocation entity = new StorageLocation();
        entity.setWarehouse(wh);
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setLocationType(request.locationType());
        entity.setActive(request.active());
        StorageLocation saved = repository.save(entity);
        MasterDtos.StorageLocationDto dto = mapper.toDto(saved);
        auditService.record("StorageLocation", saved.getId().toString(), AuditAction.CREATE, null, dto,
                "Created storage location " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.StorageLocationDto update(UUID id, MasterDtos.StorageLocationRequest request) {
        StorageLocation entity = repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Storage location not found"));
        MasterDtos.StorageLocationDto oldDto = mapper.toDto(entity);
        Warehouse wh = warehouseRepository.findById(request.warehouseId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Warehouse not found"));
        String code = request.code().trim().toUpperCase();
        if ((!entity.getCode().equalsIgnoreCase(code) || !entity.getWarehouse().getId().equals(wh.getId()))
                && repository.existsByTenantIdAndWarehouseIdAndCodeIgnoreCase(entity.getTenantId(), wh.getId(), code)) {
            throw new DomainException.DuplicateResourceException("Location code already exists in warehouse: " + code);
        }
        entity.setWarehouse(wh);
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setLocationType(request.locationType());
        entity.setActive(request.active());
        StorageLocation saved = repository.save(entity);
        MasterDtos.StorageLocationDto newDto = mapper.toDto(saved);
        auditService.record("StorageLocation", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto,
                "Updated storage location " + code);
        return newDto;
    }
}
