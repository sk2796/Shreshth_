package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.Customer;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.CustomerRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CustomerService {

    private final CustomerRepository repository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public CustomerService(CustomerRepository repository, MasterMapper mapper, AuditService auditService) {
        this.repository = repository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.CustomerDto> list(String search, Boolean active, Pageable pageable) {
        Specification<Customer> spec = Specification.where((_, _, cb) -> cb.conjunction());
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, _, cb) -> cb.or(
                    cb.like(cb.lower(root.get("code")), like),
                    cb.like(cb.lower(root.get("name")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("gstin"), "")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("phone"), "")), like)
            ));
        }
        if (active != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("active"), active));
        }
        return PageResponse.from(repository.findAll(spec, pageable).map(mapper::toDto));
    }

    @Transactional(readOnly = true)
    public MasterDtos.CustomerDto get(UUID id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Transactional
    public MasterDtos.CustomerDto create(MasterDtos.CustomerRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (repository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Customer code already exists: " + code);
        }
        String phone = request.phone() == null ? "" : request.phone().trim();
        if (!phone.isEmpty() && repository.existsByTenantIdAndPhone(tenantId, phone)) {
            throw new DomainException.DuplicateResourceException("Customer phone number already exists: " + phone);
        }
        Customer entity = new Customer();
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        Customer saved = repository.save(entity);
        MasterDtos.CustomerDto dto = mapper.toDto(saved);
        auditService.record("Customer", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created customer " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.CustomerDto update(UUID id, MasterDtos.CustomerRequest request) {
        Customer entity = findOrThrow(id);
        MasterDtos.CustomerDto oldDto = mapper.toDto(entity);
        String code = request.code().trim().toUpperCase();
        if (!entity.getCode().equalsIgnoreCase(code)
                && repository.existsByTenantIdAndCodeIgnoreCase(entity.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("Customer code already exists: " + code);
        }
        String phone = request.phone() == null ? "" : request.phone().trim();
        if (!phone.isEmpty() && repository.existsByTenantIdAndPhoneAndIdNot(entity.getTenantId(), phone, id)) {
            throw new DomainException.DuplicateResourceException("Customer phone number already exists: " + phone);
        }
        mapper.updateEntity(request, entity);
        entity.setCode(code);
        Customer saved = repository.save(entity);
        MasterDtos.CustomerDto newDto = mapper.toDto(saved);
        auditService.record("Customer", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated customer " + code);
        return newDto;
    }

    @Transactional
    public void deactivate(UUID id) {
        Customer entity = findOrThrow(id);
        MasterDtos.CustomerDto oldDto = mapper.toDto(entity);
        entity.setActive(false);
        Customer saved = repository.save(entity);
        auditService.record("Customer", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, mapper.toDto(saved),
                "Deactivated customer " + saved.getCode());
    }

    private Customer findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Customer not found"));
    }
}
