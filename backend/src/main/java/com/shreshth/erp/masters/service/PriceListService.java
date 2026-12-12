package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.PriceList;
import com.shreshth.erp.masters.entity.PriceListItem;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.PriceListRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class PriceListService {

    private final PriceListRepository repository;
    private final SkuRepository skuRepository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public PriceListService(
            PriceListRepository repository,
            SkuRepository skuRepository,
            MasterMapper mapper,
            AuditService auditService
    ) {
        this.repository = repository;
        this.skuRepository = skuRepository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.PriceListDto> list(String search, Boolean active, Pageable pageable) {
        return PageResponse.from(repository.findAll(MasterSpecs.codeAndNameSearch(search, active), pageable).map(mapper::toDto));
    }

    @Transactional(readOnly = true)
    public MasterDtos.PriceListDto get(UUID id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Transactional
    public MasterDtos.PriceListDto create(MasterDtos.PriceListRequest request) {
        validateDates(request);
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (repository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Price list code already exists: " + code);
        }
        PriceList entity = new PriceList();
        applyRequest(entity, code, request);
        PriceList saved = repository.save(entity);
        MasterDtos.PriceListDto dto = mapper.toDto(saved);
        auditService.record("PriceList", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created price list " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.PriceListDto update(UUID id, MasterDtos.PriceListRequest request) {
        validateDates(request);
        PriceList entity = findOrThrow(id);
        MasterDtos.PriceListDto oldDto = mapper.toDto(entity);
        String code = request.code().trim().toUpperCase();
        if (!entity.getCode().equalsIgnoreCase(code)
                && repository.existsByTenantIdAndCodeIgnoreCase(entity.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("Price list code already exists: " + code);
        }
        applyRequest(entity, code, request);
        PriceList saved = repository.save(entity);
        MasterDtos.PriceListDto newDto = mapper.toDto(saved);
        auditService.record("PriceList", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated price list " + code);
        return newDto;
    }

    @Transactional
    public void deactivate(UUID id) {
        PriceList entity = findOrThrow(id);
        MasterDtos.PriceListDto oldDto = mapper.toDto(entity);
        entity.setActive(false);
        PriceList saved = repository.save(entity);
        auditService.record("PriceList", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, mapper.toDto(saved),
                "Deactivated price list " + saved.getCode());
    }

    private void applyRequest(PriceList entity, String code, MasterDtos.PriceListRequest request) {
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setEffectiveFrom(request.effectiveFrom());
        entity.setEffectiveTo(request.effectiveTo());
        entity.setDefault(request.isDefault());
        entity.setActive(request.active());

        entity.getItems().clear();
        List<MasterDtos.PriceListItemRequest> itemReqs = request.items();
        if (itemReqs != null) {
            Set<UUID> seenSkus = new HashSet<>();
            for (MasterDtos.PriceListItemRequest itemReq : itemReqs) {
                if (!seenSkus.add(itemReq.skuId())) {
                    throw new DomainException.BusinessRuleViolationException("Duplicate SKU in price list");
                }
                Sku sku = skuRepository.findById(itemReq.skuId())
                        .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found: " + itemReq.skuId()));
                PriceListItem item = new PriceListItem();
                item.setTenantId(TenantContext.getCurrentTenantId().orElse(entity.getTenantId()));
                item.setPriceList(entity);
                item.setSku(sku);
                item.setUnitPrice(itemReq.unitPrice());
                item.setMinOrderQty(itemReq.minOrderQty());
                entity.getItems().add(item);
            }
        }
    }

    private static void validateDates(MasterDtos.PriceListRequest request) {
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom())) {
            throw new DomainException.BusinessRuleViolationException("effectiveTo cannot be before effectiveFrom");
        }
    }

    private PriceList findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Price list not found"));
    }
}
