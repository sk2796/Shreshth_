package com.shreshth.erp.platform;

import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.tenant.TenantContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class BackupService {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private final PlatformBackupRepository repository;
    private final PlatformProperties properties;
    private final String datasourceUrl;
    private final String datasourceUser;
    private final String datasourcePassword;

    public BackupService(
            PlatformBackupRepository repository,
            PlatformProperties properties,
            @Value("${spring.datasource.url}") String datasourceUrl,
            @Value("${spring.datasource.username}") String datasourceUser,
            @Value("${spring.datasource.password}") String datasourcePassword
    ) {
        this.repository = repository;
        this.properties = properties;
        this.datasourceUrl = datasourceUrl;
        this.datasourceUser = datasourceUser;
        this.datasourcePassword = datasourcePassword;
    }

    public List<PlatformBackup> listBackups() {
        return repository.findTop30ByOrderByCreatedAtDesc();
    }

    @Scheduled(cron = "${app.platform.backup-cron:0 0 2 * * *}")
    public void scheduledBackup() {
        if (properties.isAutoBackupEnabled()) {
            createBackup("SCHEDULED");
        }
    }

    public PlatformBackup createBackup(String backupType) {
        Path backupDir = Path.of(properties.getBackupDir()).toAbsolutePath().normalize();
        String fileName = "shreshth-erp-" + TS_FMT.format(Instant.now()) + ".dump";
        Path targetFile = backupDir.resolve(fileName).normalize();

        PlatformBackup record = new PlatformBackup();
        record.setTenantId(TenantContext.getCurrentTenantId().orElse(null));
        record.setFileName(fileName);
        record.setFilePath(targetFile.toString());
        record.setBackupType(backupType);
        record.setCreatedBy(currentUsername());

        try {
            Files.createDirectories(backupDir);
            String pgUrl = toPgUri(datasourceUrl);
            ProcessBuilder pb = new ProcessBuilder(
                    properties.getPgDumpBin(),
                    "--format=custom",
                    "--no-owner",
                    "--file=" + targetFile,
                    pgUrl
            );
            if (datasourcePassword != null && !datasourcePassword.isBlank()) {
                pb.environment().put("PGPASSWORD", datasourcePassword);
            }
            pb.redirectErrorStream(true);
            Process process = pb.start();
            boolean finished = process.waitFor(120, TimeUnit.SECONDS);
            String output = new String(process.getInputStream().readAllBytes());

            if (finished && process.exitValue() == 0 && Files.exists(targetFile)) {
                record.setSizeBytes(Files.size(targetFile));
                record.setStatus("COMPLETED");
                record.setNotes("Backup created successfully");
            } else {
                record.setStatus("FAILED");
                record.setNotes(truncate(output.isBlank() ? "pg_dump exited with code " + process.exitValue() : output));
            }
        } catch (Exception ex) {
            record.setStatus("FAILED");
            record.setNotes(truncate(ex.getMessage()));
        }
        return repository.save(record);
    }

    public byte[] loadBackupBytes(UUID id) throws IOException {
        PlatformBackup backup = repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Backup not found"));
        Path path = validateBackupPath(backup.getFilePath());
        if (!Files.exists(path)) {
            throw new DomainException.ResourceNotFoundException("Backup file not found on disk: " + backup.getFileName());
        }
        return Files.readAllBytes(path);
    }

    public PlatformBackup getBackup(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DomainException.ResourceNotFoundException("Backup not found"));
    }

    public String restoreBackup(UUID id) {
        PlatformBackup backup = getBackup(id);
        Path path = validateBackupPath(backup.getFilePath());
        if (!Files.exists(path)) {
            throw new DomainException.ResourceNotFoundException("Backup file not found on disk: " + backup.getFileName());
        }
        try {
            String pgUrl = toPgUri(datasourceUrl);
            ProcessBuilder pb = new ProcessBuilder(
                    properties.getPgRestoreBin(),
                    "--clean",
                    "--if-exists",
                    "--no-owner",
                    "--dbname=" + pgUrl,
                    path.toString()
            );
            if (datasourcePassword != null && !datasourcePassword.isBlank()) {
                pb.environment().put("PGPASSWORD", datasourcePassword);
            }
            pb.redirectErrorStream(true);
            Process process = pb.start();
            boolean finished = process.waitFor(180, TimeUnit.SECONDS);
            String output = new String(process.getInputStream().readAllBytes());
            if (!finished || process.exitValue() != 0) {
                throw new IllegalStateException("pg_restore failed: " + truncate(output));
            }
            return "Restored successfully from " + backup.getFileName();
        } catch (Exception ex) {
            throw new IllegalStateException("Restore failed: " + ex.getMessage(), ex);
        }
    }

    private Path validateBackupPath(String filePath) {
        Path base = Path.of(properties.getBackupDir()).toAbsolutePath().normalize();
        Path resolved = Path.of(filePath).toAbsolutePath().normalize();
        if (!resolved.startsWith(base)) {
            throw new IllegalArgumentException("Invalid backup path outside configured backup directory");
        }
        return resolved;
    }

    String toPgUri(String jdbcUrl) {
        String clean = jdbcUrl.startsWith("jdbc:") ? jdbcUrl.substring(5) : jdbcUrl;
        if (datasourceUser != null && !datasourceUser.isBlank() && !clean.contains("@")) {
            int schemeEnd = clean.indexOf("://");
            if (schemeEnd > 0) {
                return clean.substring(0, schemeEnd + 3) + datasourceUser + "@" + clean.substring(schemeEnd + 3);
            }
        }
        return clean;
    }

    private String currentUsername() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() ? auth.getName() : "SYSTEM";
    }

    private String truncate(String msg) {
        if (msg == null) return null;
        return msg.length() <= 480 ? msg : msg.substring(0, 480);
    }
}
