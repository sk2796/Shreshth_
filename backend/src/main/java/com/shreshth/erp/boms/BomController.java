package com.shreshth.erp.boms;

import com.shreshth.erp.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/masters/boms")
@Tag(name = "Masters - BOMs & Recipes", description = "Manufacturing and packaging Bills of Materials")
public class BomController {

    private final BomService service;

    public BomController(BomService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<BomDtos.BomDto> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) BomType bomType,
            @RequestParam(required = false) Boolean active,
            @PageableDefault(size = 20, sort = "code", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return service.list(search, bomType, active, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public BomDtos.BomDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION', 'PACKAGING')")
    public BomDtos.BomDto create(@Valid @RequestBody BomDtos.BomRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION', 'PACKAGING')")
    public BomDtos.BomDto update(@PathVariable UUID id, @Valid @RequestBody BomDtos.BomRequest request) {
        return service.update(id, request);
    }
}
