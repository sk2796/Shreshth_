package com.shreshth.erp.masters.service;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.Product;
import com.shreshth.erp.masters.entity.ProductCategory;
import com.shreshth.erp.masters.entity.TaxRate;
import com.shreshth.erp.masters.entity.Unit;
import com.shreshth.erp.masters.mapper.MasterMapper;
import com.shreshth.erp.masters.repository.ProductRepository;
import com.shreshth.erp.masters.repository.TaxRateRepository;
import com.shreshth.erp.masters.repository.UnitRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ProductService {

    private final ProductRepository repository;
    private final TaxRateRepository taxRateRepository;
    private final UnitRepository unitRepository;
    private final MasterMapper mapper;
    private final AuditService auditService;

    public ProductService(
            ProductRepository repository,
            TaxRateRepository taxRateRepository,
            UnitRepository unitRepository,
            MasterMapper mapper,
            AuditService auditService
    ) {
        this.repository = repository;
        this.taxRateRepository = taxRateRepository;
        this.unitRepository = unitRepository;
        this.mapper = mapper;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<MasterDtos.ProductDto> list(String search, ProductCategory category, Boolean active, Pageable pageable) {
        Specification<Product> spec = MasterSpecs.codeAndNameSearch(search, active);
        if (category != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("category"), category));
        }
        return PageResponse.from(repository.findAll(spec, pageable).map(mapper::toDto));
    }

    @Transactional(readOnly = true)
    public MasterDtos.ProductDto get(UUID id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Transactional
    public MasterDtos.ProductDto create(MasterDtos.ProductRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (repository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("Product code already exists: " + code);
        }
        TaxRate taxRate = taxRateRepository.findById(request.taxRateId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tax rate not found"));
        Unit baseUnit = unitRepository.findById(request.baseUnitId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Base unit not found"));

        Product entity = new Product();
        applyRequest(entity, code, request, taxRate, baseUnit);
        Product saved = repository.save(entity);
        MasterDtos.ProductDto dto = mapper.toDto(saved);
        auditService.record("Product", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created product " + code);
        return dto;
    }

    @Transactional
    public MasterDtos.ProductDto update(UUID id, MasterDtos.ProductRequest request) {
        Product entity = findOrThrow(id);
        MasterDtos.ProductDto oldDto = mapper.toDto(entity);
        String code = request.code().trim().toUpperCase();
        if (!entity.getCode().equalsIgnoreCase(code)
                && repository.existsByTenantIdAndCodeIgnoreCase(entity.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("Product code already exists: " + code);
        }
        TaxRate taxRate = taxRateRepository.findById(request.taxRateId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Tax rate not found"));
        Unit baseUnit = unitRepository.findById(request.baseUnitId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Base unit not found"));

        applyRequest(entity, code, request, taxRate, baseUnit);
        Product saved = repository.save(entity);
        MasterDtos.ProductDto newDto = mapper.toDto(saved);
        auditService.record("Product", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated product " + code);
        return newDto;
    }

    @Transactional
    public void deactivate(UUID id) {
        Product entity = findOrThrow(id);
        MasterDtos.ProductDto oldDto = mapper.toDto(entity);
        entity.setActive(false);
        Product saved = repository.save(entity);
        auditService.record("Product", saved.getId().toString(), AuditAction.STATUS_CHANGE, oldDto, mapper.toDto(saved),
                "Deactivated product " + saved.getCode());
    }

    private void applyRequest(Product entity, String code, MasterDtos.ProductRequest request, TaxRate taxRate, Unit baseUnit) {
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setCategory(request.category());
        entity.setItemType(request.itemType() != null ? request.itemType() : defaultItemType(request.category()));
        entity.setHsnCode(request.hsnCode().trim());
        entity.setTaxRate(taxRate);
        entity.setBaseUnit(baseUnit);
        entity.setShelfLifeDays(request.shelfLifeDays());
        entity.setFssaiLicenseNo(request.fssaiLicenseNo());
        entity.setDescription(request.description());
        entity.setActive(request.active());
    }

    private static com.shreshth.erp.masters.entity.ItemType defaultItemType(ProductCategory category) {
        return switch (category) {
            case RAW_WHEAT, RAW_DAL, RAW_SPICE -> com.shreshth.erp.masters.entity.ItemType.RAW_MATERIAL;
            case PACKAGING_MATERIAL -> com.shreshth.erp.masters.entity.ItemType.PACKAGING_MATERIAL;
            case BULK_FLOUR -> com.shreshth.erp.masters.entity.ItemType.SEMI_FINISHED;
            case RETAIL_PACK -> com.shreshth.erp.masters.entity.ItemType.FINISHED_GOOD;
            case BYPRODUCT_BRAN -> com.shreshth.erp.masters.entity.ItemType.BYPRODUCT;
        };
    }

    private Product findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Product not found"));
    }
}
