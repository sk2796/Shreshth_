package com.shreshth.erp.masters.controller;

import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.service.StorageLocationService;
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
@RequestMapping("/api/v1/masters/storage-locations")
@Tag(name = "Masters - Storage Locations", description = "Bins, racks, and zones inside warehouses")
public class StorageLocationController {

    private final StorageLocationService service;

    public StorageLocationController(StorageLocationService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<MasterDtos.StorageLocationDto> list(
            @RequestParam(required = false) UUID warehouseId,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 50, sort = "code", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return service.list(warehouseId, search, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'STOREKEEPER', 'PRODUCTION', 'PURCHASE')")
    public MasterDtos.StorageLocationDto create(@Valid @RequestBody MasterDtos.StorageLocationRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'STOREKEEPER', 'PRODUCTION', 'PURCHASE')")
    public MasterDtos.StorageLocationDto update(
            @PathVariable UUID id,
            @Valid @RequestBody MasterDtos.StorageLocationRequest request
    ) {
        return service.update(id, request);
    }
}
