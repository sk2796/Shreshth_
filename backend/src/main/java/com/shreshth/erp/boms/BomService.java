package com.shreshth.erp.boms;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.masters.service.MasterSpecs;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class BomService {

    private final BomRepository bomRepository;
    private final SkuRepository skuRepository;
    private final AuditService auditService;

    public BomService(BomRepository bomRepository, SkuRepository skuRepository, AuditService auditService) {
        this.bomRepository = bomRepository;
        this.skuRepository = skuRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<BomDtos.BomDto> list(String search, BomType bomType, Boolean active, Pageable pageable) {
        Specification<Bom> spec = MasterSpecs.codeAndNameSearch(search, active);
        if (bomType != null) {
            spec = spec.and((root, _, cb) -> cb.equal(root.get("bomType"), bomType));
        }
        return PageResponse.from(bomRepository.findAll(spec, pageable).map(BomService::toDto));
    }

    @Transactional(readOnly = true)
    public BomDtos.BomDto get(UUID id) {
        return toDto(bomRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("BOM not found")));
    }

    @Transactional
    public BomDtos.BomDto create(BomDtos.BomRequest request) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        String code = request.code().trim().toUpperCase();
        if (bomRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new DomainException.DuplicateResourceException("BOM code already exists: " + code);
        }
        Bom bom = new Bom();
        applyRequest(bom, code, request, tenantId);
        Bom saved = bomRepository.save(bom);
        BomDtos.BomDto dto = toDto(saved);
        auditService.record("Bom", saved.getId().toString(), AuditAction.CREATE, null, dto, "Created BOM " + code);
        return dto;
    }

    @Transactional
    public BomDtos.BomDto update(UUID id, BomDtos.BomRequest request) {
        Bom bom = bomRepository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("BOM not found"));
        BomDtos.BomDto oldDto = toDto(bom);
        String code = request.code().trim().toUpperCase();
        if (!bom.getCode().equalsIgnoreCase(code)
                && bomRepository.existsByTenantIdAndCodeIgnoreCase(bom.getTenantId(), code)) {
            throw new DomainException.DuplicateResourceException("BOM code already exists: " + code);
        }
        applyRequest(bom, code, request, bom.getTenantId());
        Bom saved = bomRepository.save(bom);
        BomDtos.BomDto newDto = toDto(saved);
        auditService.record("Bom", saved.getId().toString(), AuditAction.UPDATE, oldDto, newDto, "Updated BOM " + code);
        return newDto;
    }

    private void applyRequest(Bom bom, String code, BomDtos.BomRequest request, UUID tenantId) {
        Sku outputSku = skuRepository.findById(request.outputSkuId())
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Output SKU not found"));
        bom.setCode(code);
        bom.setName(request.name().trim());
        bom.setBomType(request.bomType());
        bom.setOutputSku(outputSku);
        bom.setOutputQty(request.outputQty());
        bom.setExpectedYieldPercent(request.expectedYieldPercent());
        bom.setVersionNo(request.versionNo());
        bom.setActive(request.active());

        bom.getComponents().clear();
        for (BomDtos.BomComponentRequest compReq : request.components()) {
            Sku compSku = skuRepository.findById(compReq.componentSkuId())
                    .orElseThrow(() -> new DomainException.ResourceNotFoundException(
                            "Component SKU not found: " + compReq.componentSkuId()));
            BomComponent comp = new BomComponent();
            comp.setTenantId(tenantId);
            comp.setBom(bom);
            comp.setComponentSku(compSku);
            comp.setQtyPerBatch(compReq.qtyPerBatch());
            comp.setPackaging(compReq.isPackaging());
            comp.setNotes(compReq.notes());
            bom.getComponents().add(comp);
        }
    }

    public static BomDtos.BomDto toDto(Bom bom) {
        var components = bom.getComponents().stream()
                .map(c -> new BomDtos.BomComponentDto(
                        c.getId(),
                        c.getComponentSku().getId(),
                        c.getComponentSku().getCode(),
                        c.getComponentSku().getName(),
                        c.getQtyPerBatch(),
                        c.isPackaging(),
                        c.getNotes()
                ))
                .toList();
        return new BomDtos.BomDto(
                bom.getId(),
                bom.getCode(),
                bom.getName(),
                bom.getBomType(),
                bom.getOutputSku().getId(),
                bom.getOutputSku().getCode(),
                bom.getOutputSku().getName(),
                bom.getOutputQty(),
                bom.getExpectedYieldPercent(),
                bom.getVersionNo(),
                bom.isActive(),
                components,
                bom.getCreatedAt(),
                bom.getUpdatedAt()
        );
    }
}
