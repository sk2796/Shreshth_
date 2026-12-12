-- Phase 1 Baseline Schema: Multi-Tenant Core, Security, Audit Trail, and Masters

CREATE TABLE tenants (
    id                  UUID PRIMARY KEY,
    code                VARCHAR(40)  NOT NULL UNIQUE,
    name                VARCHAR(180) NOT NULL,
    gstin               VARCHAR(15),
    state_code          VARCHAR(2),
    address             VARCHAR(500),
    phone               VARCHAR(20),
    email               VARCHAR(160),
    expected_yield_min  NUMERIC(6,3) NOT NULL DEFAULT 96.000,
    expected_yield_max  NUMERIC(6,3) NOT NULL DEFAULT 98.000,
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_tenants_yield_range CHECK (expected_yield_min <= expected_yield_max)
);

CREATE TABLE users (
    id                      UUID PRIMARY KEY,
    tenant_id               UUID         NOT NULL REFERENCES tenants(id),
    username                VARCHAR(80)  NOT NULL,
    email                   VARCHAR(160) NOT NULL,
    full_name               VARCHAR(160) NOT NULL,
    password_hash           VARCHAR(255) NOT NULL,
    role                    VARCHAR(30)  NOT NULL,
    active                  BOOLEAN      NOT NULL DEFAULT TRUE,
    failed_login_attempts   INTEGER      NOT NULL DEFAULT 0,
    locked_until            TIMESTAMPTZ,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by              VARCHAR(120),
    updated_by              VARCHAR(120),
    version                 BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_users_tenant_username UNIQUE (tenant_id, username),
    CONSTRAINT uq_users_tenant_email UNIQUE (tenant_id, email)
);
CREATE INDEX idx_users_tenant ON users (tenant_id);

CREATE TABLE refresh_tokens (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID        NOT NULL REFERENCES tenants(id),
    user_id             UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash          VARCHAR(64) NOT NULL UNIQUE,
    expires_at          TIMESTAMPTZ NOT NULL,
    revoked_at          TIMESTAMPTZ,
    replaced_by_hash    VARCHAR(64),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT      NOT NULL DEFAULT 0
);
CREATE INDEX idx_refresh_tokens_tenant_user ON refresh_tokens (tenant_id, user_id);

CREATE TABLE audit_events (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    actor           VARCHAR(120) NOT NULL,
    action          VARCHAR(40)  NOT NULL,
    entity_type     VARCHAR(80)  NOT NULL,
    entity_id       VARCHAR(80)  NOT NULL,
    occurred_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    old_value       JSONB,
    new_value       JSONB,
    correlation_id  VARCHAR(64),
    summary         VARCHAR(300),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX idx_audit_events_tenant_occurred ON audit_events (tenant_id, occurred_at DESC);
CREATE INDEX idx_audit_events_tenant_entity ON audit_events (tenant_id, entity_type, entity_id);

-- Masters: Units
CREATE TABLE units (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID          NOT NULL REFERENCES tenants(id),
    code                VARCHAR(20)   NOT NULL,
    name                VARCHAR(80)   NOT NULL,
    conversion_to_kg    NUMERIC(15,3) NOT NULL DEFAULT 1.000,
    active              BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_units_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT chk_units_conversion_positive CHECK (conversion_to_kg > 0)
);
CREATE INDEX idx_units_tenant ON units (tenant_id);

-- Masters: GST Tax Rates
CREATE TABLE tax_rates (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    code            VARCHAR(30)  NOT NULL,
    name            VARCHAR(120) NOT NULL,
    hsn_code        VARCHAR(12)  NOT NULL,
    cgst_percent    NUMERIC(6,3) NOT NULL DEFAULT 0.000,
    sgst_percent    NUMERIC(6,3) NOT NULL DEFAULT 0.000,
    igst_percent    NUMERIC(6,3) NOT NULL DEFAULT 0.000,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_tax_rates_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT chk_tax_rates_igst_split CHECK (cgst_percent + sgst_percent = igst_percent)
);
CREATE INDEX idx_tax_rates_tenant ON tax_rates (tenant_id);

-- Masters: Warehouses
CREATE TABLE warehouses (
    id              UUID PRIMARY KEY,
    tenant_id       UUID          NOT NULL REFERENCES tenants(id),
    code            VARCHAR(30)   NOT NULL,
    name            VARCHAR(140)  NOT NULL,
    warehouse_type  VARCHAR(30)   NOT NULL,
    address         VARCHAR(300),
    capacity_kg     NUMERIC(15,3),
    active          BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_warehouses_tenant_code UNIQUE (tenant_id, code)
);
CREATE INDEX idx_warehouses_tenant ON warehouses (tenant_id);

-- Masters: Farmers / Suppliers
CREATE TABLE farmers (
    id              UUID PRIMARY KEY,
    tenant_id       UUID          NOT NULL REFERENCES tenants(id),
    code            VARCHAR(30)   NOT NULL,
    name            VARCHAR(160)  NOT NULL,
    phone           VARCHAR(20)   NOT NULL,
    village         VARCHAR(120),
    district        VARCHAR(120),
    state           VARCHAR(80),
    address         VARCHAR(400),
    bank_account_no VARCHAR(34),
    ifsc_code       VARCHAR(15),
    upi_id          VARCHAR(100),
    opening_balance NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    active          BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_farmers_tenant_code UNIQUE (tenant_id, code)
);
CREATE INDEX idx_farmers_tenant_name ON farmers (tenant_id, name);

-- Masters: Customers
CREATE TABLE customers (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID          NOT NULL REFERENCES tenants(id),
    code                VARCHAR(30)   NOT NULL,
    name                VARCHAR(180)  NOT NULL,
    trade_name          VARCHAR(180),
    gstin               VARCHAR(15),
    state_code          VARCHAR(2),
    phone               VARCHAR(20),
    email               VARCHAR(160),
    billing_address     VARCHAR(400),
    shipping_address    VARCHAR(400),
    credit_limit        NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    payment_terms_days  INTEGER       NOT NULL DEFAULT 15,
    opening_balance     NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    active              BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_customers_tenant_code UNIQUE (tenant_id, code)
);
CREATE INDEX idx_customers_tenant_name ON customers (tenant_id, name);

-- Masters: Products
CREATE TABLE products (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    code            VARCHAR(40)  NOT NULL,
    name            VARCHAR(180) NOT NULL,
    category        VARCHAR(30)  NOT NULL,
    hsn_code        VARCHAR(12)  NOT NULL,
    tax_rate_id     UUID         NOT NULL REFERENCES tax_rates(id),
    base_unit_id    UUID         NOT NULL REFERENCES units(id),
    description     VARCHAR(400),
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_products_tenant_code UNIQUE (tenant_id, code)
);
CREATE INDEX idx_products_tenant ON products (tenant_id);

-- Masters: SKUs (5 kg, 10 kg retail packs, bulk flour, bran, raw wheat)
CREATE TABLE skus (
    id                      UUID PRIMARY KEY,
    tenant_id               UUID          NOT NULL REFERENCES tenants(id),
    product_id              UUID          NOT NULL REFERENCES products(id),
    unit_id                 UUID          NOT NULL REFERENCES units(id),
    code                    VARCHAR(50)   NOT NULL,
    name                    VARCHAR(180)  NOT NULL,
    pack_weight_kg          NUMERIC(15,3) NOT NULL,
    mrp                     NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    default_selling_price   NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    reorder_level_qty       NUMERIC(15,3) NOT NULL DEFAULT 0.000,
    barcode                 VARCHAR(64),
    active                  BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by              VARCHAR(120),
    updated_by              VARCHAR(120),
    version                 BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_skus_tenant_code UNIQUE (tenant_id, code),
    CONSTRAINT chk_skus_pack_weight_positive CHECK (pack_weight_kg > 0)
);
CREATE INDEX idx_skus_tenant_product ON skus (tenant_id, product_id);

-- Masters: Price Lists
CREATE TABLE price_lists (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    code            VARCHAR(40)  NOT NULL,
    name            VARCHAR(160) NOT NULL,
    effective_from  DATE         NOT NULL,
    effective_to    DATE,
    is_default      BOOLEAN      NOT NULL DEFAULT FALSE,
    active          BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_price_lists_tenant_code UNIQUE (tenant_id, code)
);
CREATE INDEX idx_price_lists_tenant ON price_lists (tenant_id);

CREATE TABLE price_list_items (
    id              UUID PRIMARY KEY,
    tenant_id       UUID          NOT NULL REFERENCES tenants(id),
    price_list_id   UUID          NOT NULL REFERENCES price_lists(id) ON DELETE CASCADE,
    sku_id          UUID          NOT NULL REFERENCES skus(id),
    unit_price      NUMERIC(15,2) NOT NULL,
    min_order_qty   NUMERIC(15,3) NOT NULL DEFAULT 1.000,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_price_list_item UNIQUE (tenant_id, price_list_id, sku_id)
);
CREATE INDEX idx_price_list_items_list ON price_list_items (tenant_id, price_list_id);
