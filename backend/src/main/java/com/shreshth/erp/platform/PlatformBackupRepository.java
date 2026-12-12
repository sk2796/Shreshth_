package com.shreshth.erp.platform;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlatformBackupRepository extends JpaRepository<PlatformBackup, UUID> {
    List<PlatformBackup> findTop30ByOrderByCreatedAtDesc();
}
