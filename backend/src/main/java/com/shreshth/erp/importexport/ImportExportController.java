package com.shreshth.erp.importexport;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/import-export")
@Tag(name = "Import & Export", description = "Excel/CSV template download, validated bulk import, and XLSX/CSV/PDF exports")
public class ImportExportController {

    private final TabularExportService exportService;
    private final BulkImportService importService;

    public ImportExportController(TabularExportService exportService, BulkImportService importService) {
        this.exportService = exportService;
        this.importService = importService;
    }

    @GetMapping("/templates/{entity}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> downloadTemplate(
            @PathVariable String entity,
            @RequestParam(defaultValue = "xlsx") String format
    ) {
        return toResponse(importService.generateTemplate(entity, format));
    }

    @PostMapping(value = "/import/{entity}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'PURCHASE', 'SALES', 'ACCOUNTS')")
    public BulkImportService.ImportResultDto importData(
            @PathVariable String entity,
            @RequestParam("file") MultipartFile file
    ) {
        return importService.importFile(entity, file);
    }

    @GetMapping("/export/{resource}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> exportResource(
            @PathVariable String resource,
            @RequestParam(defaultValue = "xlsx") String format
    ) {
        return toResponse(exportService.exportResource(resource, format));
    }

    private static ResponseEntity<byte[]> toResponse(TabularExportService.ExportPayload payload) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.attachment().filename(payload.filename()).build());
        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .body(payload.bytes());
    }
}
