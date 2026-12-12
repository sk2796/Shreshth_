-- Phase 8: Platform Backup History & Cloud Sync Tracking

CREATE TABLE platform_backups (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID REFERENCES tenants(id) ON DELETE CASCADE,
    file_name       VARCHAR(255) NOT NULL,
    file_path       VARCHAR(500) NOT NULL,
    size_bytes      BIGINT NOT NULL DEFAULT 0,
    backup_type     VARCHAR(20) NOT NULL,
    status          VARCHAR(20) NOT NULL,
    notes           VARCHAR(500),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_platform_backups_created ON platform_backups(created_at DESC);

CREATE TABLE platform_sync_runs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID REFERENCES tenants(id) ON DELETE CASCADE,
    target_url      VARCHAR(500) NOT NULL,
    direction       VARCHAR(20) NOT NULL,
    status          VARCHAR(20) NOT NULL,
    records_synced  INTEGER NOT NULL DEFAULT 0,
    message         VARCHAR(500),
    started_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at    TIMESTAMPTZ
);

CREATE INDEX idx_platform_sync_runs_started ON platform_sync_runs(started_at DESC);
