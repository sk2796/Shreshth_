package com.shreshth.erp.platform;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.platform")
public class PlatformProperties {

    private String backupDir = "./backups";
    private String pgDumpBin = "pg_dump";
    private String pgRestoreBin = "pg_restore";
    private String backupCron = "0 0 2 * * *";
    private boolean autoBackupEnabled = false;
    private String cloudSyncUrl = "";
    private String cloudSyncUsername = "";
    private String cloudSyncPassword = "";
    private boolean autoSyncEnabled = false;
    private String syncCron = "0 */15 * * * *";
    private boolean desktopMode = false;

    public String getBackupDir() { return backupDir; }
    public void setBackupDir(String backupDir) { this.backupDir = backupDir; }
    public String getPgDumpBin() { return pgDumpBin; }
    public void setPgDumpBin(String pgDumpBin) { this.pgDumpBin = pgDumpBin; }
    public String getPgRestoreBin() { return pgRestoreBin; }
    public void setPgRestoreBin(String pgRestoreBin) { this.pgRestoreBin = pgRestoreBin; }
    public String getBackupCron() { return backupCron; }
    public void setBackupCron(String backupCron) { this.backupCron = backupCron; }
    public boolean isAutoBackupEnabled() { return autoBackupEnabled; }
    public void setAutoBackupEnabled(boolean autoBackupEnabled) { this.autoBackupEnabled = autoBackupEnabled; }
    public String getCloudSyncUrl() { return cloudSyncUrl; }
    public void setCloudSyncUrl(String cloudSyncUrl) { this.cloudSyncUrl = cloudSyncUrl; }
    public String getCloudSyncUsername() { return cloudSyncUsername; }
    public void setCloudSyncUsername(String cloudSyncUsername) { this.cloudSyncUsername = cloudSyncUsername; }
    public String getCloudSyncPassword() { return cloudSyncPassword; }
    public void setCloudSyncPassword(String cloudSyncPassword) { this.cloudSyncPassword = cloudSyncPassword; }
    public boolean isAutoSyncEnabled() { return autoSyncEnabled; }
    public void setAutoSyncEnabled(boolean autoSyncEnabled) { this.autoSyncEnabled = autoSyncEnabled; }
    public String getSyncCron() { return syncCron; }
    public void setSyncCron(String syncCron) { this.syncCron = syncCron; }
    public boolean isDesktopMode() { return desktopMode; }
    public void setDesktopMode(boolean desktopMode) { this.desktopMode = desktopMode; }
}
