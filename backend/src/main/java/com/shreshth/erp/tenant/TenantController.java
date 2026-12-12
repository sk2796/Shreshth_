package com.shreshth.erp.tenant;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tenant")
@Tag(name = "Tenant Settings", description = "Current tenant configuration and expected milling yield range")
public class TenantController {

    private final TenantService tenantService;

    public TenantController(TenantService tenantService) {
        this.tenantService = tenantService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public TenantDto getCurrentTenant() {
        return tenantService.getCurrentTenant();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public TenantDto updateSettings(@Valid @RequestBody TenantSettingsRequest request) {
        return tenantService.updateCurrentTenantSettings(request);
    }
}
