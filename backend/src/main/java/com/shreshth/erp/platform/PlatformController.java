package com.shreshth.erp.platform;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/platform")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Platform - Backups & Cloud Sync", description = "PostgreSQL backup/restore and offline-first cloud sync")
public class PlatformController {

    private final BackupService backupService;
    private final CloudSyncService cloudSyncService;

    public PlatformController(BackupService backupService, CloudSyncService cloudSyncService) {
        this.backupService = backupService;
        this.cloudSyncService = cloudSyncService;
    }

    @GetMapping("/backups")
    public List<PlatformBackup> listBackups() {
        return backupService.listBackups();
    }

    @PostMapping("/backups")
    public PlatformBackup createBackup() {
        return backupService.createBackup("MANUAL");
    }

    @GetMapping("/backups/{id}/download")
    public ResponseEntity<byte[]> downloadBackup(@PathVariable UUID id) throws IOException {
        PlatformBackup meta = backupService.getBackup(id);
        byte[] bytes = backupService.loadBackupBytes(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + meta.getFileName() + "\"")
                .body(bytes);
    }

    @PostMapping("/backups/{id}/restore")
    public Map<String, String> restoreBackup(@PathVariable UUID id) {
        return Map.of("message", backupService.restoreBackup(id));
    }

    @GetMapping("/sync/status")
    public CloudSyncService.SyncStatusDto syncStatus() {
        return cloudSyncService.getStatus();
    }

    @PostMapping("/sync/now")
    public PlatformSyncRun syncNow() {
        return cloudSyncService.triggerSync();
    }
}
