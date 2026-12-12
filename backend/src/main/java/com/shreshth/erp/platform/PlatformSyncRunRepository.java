package com.shreshth.erp.platform;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlatformSyncRunRepository extends JpaRepository<PlatformSyncRun, UUID> {
    List<PlatformSyncRun> findTop20ByOrderByStartedAtDesc();
}
