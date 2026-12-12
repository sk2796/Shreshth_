-- Phase 2A: Blueprint Master Extensions, Storage Locations, BOMs, Approvals, Attachments, Double-Entry Accounting

ALTER TABLE farmers
    ADD COLUMN vendor_type        VARCHAR(30)   NOT NULL DEFAULT 'FARMER',
    ADD COLUMN gstin              VARCHAR(15),
    ADD COLUMN state_code         VARCHAR(2),
    ADD COLUMN payment_terms_days INTEGER       NOT NULL DEFAULT 0,
    ADD COLUMN credit_limit       NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN materials_supplied VARCHAR(300);

ALTER TABLE customers
    ADD COLUMN customer_category VARCHAR(30)  NOT NULL DEFAULT 'WHOLESALE',
    ADD COLUMN territory         VARCHAR(100);

ALTER TABLE products
    ADD COLUMN item_type        VARCHAR(30) NOT NULL DEFAULT 'FINISHED_GOOD',
    ADD COLUMN shelf_life_days  INTEGER,
    ADD COLUMN fssai_license_no VARCHAR(30);

ALTER TABLE skus
    ADD COLUMN shelf_life_days  INTEGER,
    ADD COLUMN fssai_license_no VARCHAR(30);

CREATE TABLE storage_locations (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    warehouse_id    UUID         NOT NULL REFERENCES warehouses(id),
    code            VARCHAR(40)  NOT NULL,
    name            VARCHAR(140) NOT NULL,
    location_type   VARCHAR(30)  NOT NULL DEFAULT 'BIN',
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_storage_locations_wh_code UNIQUE (tenant_id, warehouse_id, code)
);
CREATE INDEX idx_storage_locations_tenant ON storage_locations (tenant_id, warehouse_id);

CREATE TABLE boms (
    id                      UUID PRIMARY KEY,
    tenant_id               UUID          NOT NULL REFERENCES tenants(id),
    code                    VARCHAR(40)   NOT NULL,
    name                    VARCHAR(160)  NOT NULL,
    bom_type                VARCHAR(20)   NOT NULL,
    output_sku_id           UUID          NOT NULL REFERENCES skus(id),
    output_qty              NUMERIC(15,3) NOT NULL DEFAULT 100.000,
    expected_yield_percent  NUMERIC(6,3)  NOT NULL DEFAULT 98.000,
    version_no              INTEGER       NOT NULL DEFAULT 1,
    active                  BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by              VARCHAR(120),
    updated_by              VARCHAR(120),
    version                 BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_boms_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT chk_boms_output_positive CHECK (output_qty > 0)
);
CREATE INDEX idx_boms_tenant_sku ON boms (tenant_id, output_sku_id);

CREATE TABLE bom_components (
    id                UUID PRIMARY KEY,
    tenant_id         UUID          NOT NULL REFERENCES tenants(id),
    bom_id            UUID          NOT NULL REFERENCES boms(id) ON DELETE CASCADE,
    component_sku_id  UUID          NOT NULL REFERENCES skus(id),
    qty_per_batch     NUMERIC(15,3) NOT NULL,
    is_packaging      BOOLEAN       NOT NULL DEFAULT FALSE,
    notes             VARCHAR(250),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by        VARCHAR(120),
    updated_by        VARCHAR(120),
    version           BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_bom_comp_qty_positive CHECK (qty_per_batch > 0)
);
CREATE INDEX idx_bom_components_bom ON bom_components (tenant_id, bom_id);

CREATE TABLE approval_logs (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    approval_type   VARCHAR(50)  NOT NULL,
    reference_type  VARCHAR(60)  NOT NULL,
    reference_id    UUID         NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    requested_by    VARCHAR(120) NOT NULL,
    requested_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    approved_by     VARCHAR(120),
    approved_at     TIMESTAMPTZ,
    reason          VARCHAR(300),
    comments        VARCHAR(400),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX idx_approval_logs_tenant_status ON approval_logs (tenant_id, status, requested_at DESC);

CREATE TABLE document_attachments (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    reference_type  VARCHAR(60)  NOT NULL,
    reference_id    UUID         NOT NULL,
    file_name       VARCHAR(255) NOT NULL,
    content_type    VARCHAR(120) NOT NULL,
    size_bytes      BIGINT       NOT NULL,
    storage_path    VARCHAR(500) NOT NULL,
    uploaded_by     VARCHAR(120) NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX idx_doc_attach_ref ON document_attachments (tenant_id, reference_type, reference_id);

CREATE TABLE ledger_accounts (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    code            VARCHAR(30)  NOT NULL,
    name            VARCHAR(160) NOT NULL,
    account_type    VARCHAR(20)  NOT NULL,
    account_group   VARCHAR(80)  NOT NULL,
    system_role     VARCHAR(50),
    is_system       BOOLEAN      NOT NULL DEFAULT FALSE,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_ledger_accounts_code UNIQUE (tenant_id, code)
);
CREATE INDEX idx_ledger_accounts_tenant_role ON ledger_accounts (tenant_id, system_role);

CREATE TABLE journal_entries (
    id              UUID PRIMARY KEY,
    tenant_id       UUID          NOT NULL REFERENCES tenants(id),
    entry_no        VARCHAR(40)   NOT NULL,
    entry_date      DATE          NOT NULL,
    source_type     VARCHAR(50)   NOT NULL,
    source_id       UUID,
    description     VARCHAR(300)  NOT NULL,
    status          VARCHAR(20)   NOT NULL DEFAULT 'POSTED',
    reversal_of_id  UUID          REFERENCES journal_entries(id),
    total_debit     NUMERIC(15,2) NOT NULL,
    total_credit    NUMERIC(15,2) NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_journal_entries_no UNIQUE (tenant_id, entry_no),
    CONSTRAINT chk_journal_balanced CHECK (total_debit = total_credit AND total_debit > 0)
);
CREATE INDEX idx_journal_entries_tenant_date ON journal_entries (tenant_id, entry_date DESC);

CREATE TABLE journal_lines (
    id                UUID PRIMARY KEY,
    tenant_id         UUID          NOT NULL REFERENCES tenants(id),
    journal_entry_id  UUID          NOT NULL REFERENCES journal_entries(id) ON DELETE CASCADE,
    account_id        UUID          NOT NULL REFERENCES ledger_accounts(id),
    party_type        VARCHAR(30),
    party_id          UUID,
    debit             NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    credit            NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    narration         VARCHAR(250),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by        VARCHAR(120),
    updated_by        VARCHAR(120),
    version           BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_journal_line_non_neg CHECK (debit >= 0 AND credit >= 0 AND (debit > 0 OR credit > 0))
);
CREATE INDEX idx_journal_lines_account ON journal_lines (tenant_id, account_id);
CREATE INDEX idx_journal_lines_party ON journal_lines (tenant_id, party_type, party_id);

CREATE TABLE tax_transactions (
    id                UUID PRIMARY KEY,
    tenant_id         UUID          NOT NULL REFERENCES tenants(id),
    journal_entry_id  UUID          NOT NULL REFERENCES journal_entries(id),
    tax_direction     VARCHAR(10)   NOT NULL,
    source_type       VARCHAR(50)   NOT NULL,
    source_id         UUID          NOT NULL,
    tx_date           DATE          NOT NULL,
    hsn_code          VARCHAR(12),
    taxable_amount    NUMERIC(15,2) NOT NULL,
    cgst_amount       NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    sgst_amount       NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    igst_amount       NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by        VARCHAR(120),
    updated_by        VARCHAR(120),
    version           BIGINT        NOT NULL DEFAULT 0
);
CREATE INDEX idx_tax_tx_tenant_date ON tax_transactions (tenant_id, tx_date);
