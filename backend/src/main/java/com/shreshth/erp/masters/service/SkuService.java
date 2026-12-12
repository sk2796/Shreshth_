package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.Product;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.Unit;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.ProductRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.repository.UnitRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class SkuService {

    private final SkuRepository repository;
    private final ProductRepository productRepository;
    private final UnitRepository unitRepository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public SkuService(
            SkuRepository repository,
            ProductRepository productRepository,
            UnitRepository unitRepository,
            MasterMapper mapper,
            AuditService auditService
    ) {
        this.repository = repository;
        this.productRepository = productRepository;
        this.unitRepository = unitRepository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.SkuDto> list(String search, UUID productId, Boolean active, Pageable pageable) {
        Specification<Sku> spec = MasterSpecs.codeAndNameSearch(search, active);
        if (productId != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("product").get("id"), productId));
        }
        return PageResponse.from(repository.findAll(spec, pageable).map(mapper::toDto));
    }

    @Transactional(readOnly = true)
    public MasterDtos.SkuDto get(UUID id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Transactional
    public MasterDtos.SkuDto create(MasterDtos.SkuRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (repository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("SKU code already exists: " + code);
        }
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Product not found"));
        Unit unit = unitRepository.findById(request.unitId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Unit not found"));

        Sku entity = new Sku();
        applyRequest(entity, code, request, product, unit);
        Sku saved = repository.save(entity);
        MasterDtos.SkuDto dto = mapper.toDto(saved);
        auditService.record("Sku", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created SKU " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.SkuDto update(UUID id, MasterDtos.SkuRequest request) {
        Sku entity = findOrThrow(id);
        MasterDtos.SkuDto oldDto = mapper.toDto(entity);
        String code = request.code().trim().toUpperCase();
        if (!entity.getCode().equalsIgnoreCase(code)
                && repository.existsByTenantIdAndCodeIgnoreCase(entity.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("SKU code already exists: " + code);
        }
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Product not found"));
        Unit unit = unitRepository.findById(request.unitId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Unit not found"));

        applyRequest(entity, code, request, product, unit);
        Sku saved = repository.save(entity);
        MasterDtos.SkuDto newDto = mapper.toDto(saved);
        auditService.record("Sku", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated SKU " + code);
        return newDto;
    }

    @Transactional
    public void deactivate(UUID id) {
        Sku entity = findOrThrow(id);
        MasterDtos.SkuDto oldDto = mapper.toDto(entity);
        entity.setActive(false);
        Sku saved = repository.save(entity);
        auditService.record("Sku", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, mapper.toDto(saved),
                "Deactivated SKU " + saved.getCode());
    }

    private void applyRequest(Sku entity, String code, MasterDtos.SkuRequest request, Product product, Unit unit) {
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setProduct(product);
        entity.setUnit(unit);
        entity.setPackWeightKg(request.packWeightKg());
        entity.setMrp(request.mrp());
        entity.setDefaultSellingPrice(request.defaultSellingPrice());
        entity.setReorderLevelQty(request.reorderLevelQty());
        entity.setBarcode(request.barcode());
        entity.setShelfLifeDays(request.shelfLifeDays());
        entity.setFssaiLicenseNo(request.fssaiLicenseNo());
        entity.setActive(request.active());
        boolean defaultSellable = product.getItemType() == com.shreshth.erp.masters.entity.ItemType.FINISHED_GOOD
                || product.getItemType() == com.shreshth.erp.masters.entity.ItemType.BYPRODUCT
                || product.getItemType() == com.shreshth.erp.masters.entity.ItemType.SEMI_FINISHED;
        entity.setSellable(request.sellable() != null ? request.sellable() : defaultSellable);
    }

    private Sku findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("SKU not found"));
    }
}
