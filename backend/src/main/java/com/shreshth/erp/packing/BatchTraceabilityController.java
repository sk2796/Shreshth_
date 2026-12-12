package com.shreshth.erp.packing;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/inventory/batches")
@Tag(name = "Inventory & Stock Ledger", description = "Batch traceability from FG back to milling and raw grain lots")
public class BatchTraceabilityController {

    private final BatchTraceabilityService service;

    public BatchTraceabilityController(BatchTraceabilityService service) {
        this.service = service;
    }

    @GetMapping("/{id}/traceability")
    @PreAuthorize("isAuthenticated()")
    public BatchTraceabilityService.BatchTraceabilityDto traceability(@PathVariable UUID id) {
        return service.traceBackward(id);
    }
}
