package com.shreshth.erp.masters.controller;

import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.masters.service.WarehouseService;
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
@RequestMapping("/api/v1/masters/warehouses")
@Tag(name = "Masters - Warehouses", description = "Raw grain, bulk flour, finished goods, and byproduct warehouses")
public class WarehouseController {

    private final WarehouseService service;

    public WarehouseController(WarehouseService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<MasterDtos.WarehouseDto> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) WarehouseType type,
            @RequestParam(required = false) Boolean active,
            @PageableDefault(size = 20, sort = "code", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return service.list(search, type, active, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public MasterDtos.WarehouseDto get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION', 'PURCHASE')")
    public MasterDtos.WarehouseDto create(@Valid @RequestBody MasterDtos.WarehouseRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCTION', 'PURCHASE')")
    public MasterDtos.WarehouseDto update(@PathVariable UUID id, @Valid @RequestBody MasterDtos.WarehouseRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void deactivate(@PathVariable UUID id) {
        service.deactivate(id);
    }
}
