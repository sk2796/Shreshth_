-- Phase 2B: Procurement (Indents, POs, GRNs + QC, Purchase Invoices, Returns, Vendor Payments) & Stock Batches/Ledger

CREATE TABLE purchase_indents (
    id              UUID PRIMARY KEY,
    tenant_id       UUID         NOT NULL REFERENCES tenants(id),
    indent_no       VARCHAR(40)  NOT NULL,
    indent_date     DATE         NOT NULL,
    required_by     DATE,
    department      VARCHAR(60)  NOT NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    remarks         VARCHAR(300),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_purchase_indents_no UNIQUE (tenant_id, indent_no)
);
CREATE INDEX idx_purchase_indents_tenant ON purchase_indents (tenant_id, indent_date DESC);

CREATE TABLE purchase_indent_lines (
    id              UUID PRIMARY KEY,
    tenant_id       UUID          NOT NULL REFERENCES tenants(id),
    indent_id       UUID          NOT NULL REFERENCES purchase_indents(id) ON DELETE CASCADE,
    sku_id          UUID          NOT NULL REFERENCES skus(id),
    requested_qty   NUMERIC(15,3) NOT NULL,
    ordered_qty     NUMERIC(15,3) NOT NULL DEFAULT 0.000,
    remarks         VARCHAR(250),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_indent_qty_pos CHECK (requested_qty > 0)
);

CREATE TABLE purchase_orders (
    id              UUID PRIMARY KEY,
    tenant_id       UUID          NOT NULL REFERENCES tenants(id),
    po_no           VARCHAR(40)   NOT NULL,
    po_date         DATE          NOT NULL,
    expected_date   DATE,
    vendor_id       UUID          NOT NULL REFERENCES farmers(id),
    warehouse_id    UUID          NOT NULL REFERENCES warehouses(id),
    indent_id       UUID          REFERENCES purchase_indents(id),
    status          VARCHAR(25)   NOT NULL DEFAULT 'DRAFT',
    approved_by     VARCHAR(120),
    approved_at     TIMESTAMPTZ,
    total_amount    NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    remarks         VARCHAR(300),
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_purchase_orders_no UNIQUE (tenant_id, po_no)
);
CREATE INDEX idx_purchase_orders_tenant_vendor ON purchase_orders (tenant_id, vendor_id, po_date DESC);

CREATE TABLE purchase_order_lines (
    id              UUID PRIMARY KEY,
    tenant_id       UUID          NOT NULL REFERENCES tenants(id),
    po_id           UUID          NOT NULL REFERENCES purchase_orders(id) ON DELETE CASCADE,
    sku_id          UUID          NOT NULL REFERENCES skus(id),
    ordered_qty     NUMERIC(15,3) NOT NULL,
    received_qty    NUMERIC(15,3) NOT NULL DEFAULT 0.000,
    unit_rate       NUMERIC(15,2) NOT NULL,
    tax_rate_id     UUID          NOT NULL REFERENCES tax_rates(id),
    line_amount     NUMERIC(15,2) NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_po_qty_pos CHECK (ordered_qty > 0 AND unit_rate >= 0)
);

CREATE TABLE goods_receipts (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID          NOT NULL REFERENCES tenants(id),
    grn_no              VARCHAR(40)   NOT NULL,
    receipt_date        DATE          NOT NULL,
    vendor_id           UUID          NOT NULL REFERENCES farmers(id),
    po_id               UUID          REFERENCES purchase_orders(id),
    warehouse_id        UUID          NOT NULL REFERENCES warehouses(id),
    storage_location_id UUID          REFERENCES storage_locations(id),
    vehicle_no          VARCHAR(30),
    weighbridge_slip_no VARCHAR(50),
    status              VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    qc_status           VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    qc_checked_by       VARCHAR(120),
    qc_checked_at       TIMESTAMPTZ,
    qc_remarks          VARCHAR(300),
    remarks             VARCHAR(300),
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_goods_receipts_no UNIQUE (tenant_id, grn_no)
);
CREATE INDEX idx_goods_receipts_tenant ON goods_receipts (tenant_id, receipt_date DESC);

CREATE TABLE goods_receipt_lines (
    id                      UUID PRIMARY KEY,
    tenant_id               UUID          NOT NULL REFERENCES tenants(id),
    grn_id                  UUID          NOT NULL REFERENCES goods_receipts(id) ON DELETE CASCADE,
    po_line_id              UUID          REFERENCES purchase_order_lines(id),
    sku_id                  UUID          NOT NULL REFERENCES skus(id),
    bag_count               INTEGER,
    gross_weight_kg         NUMERIC(15,3),
    tare_weight_kg          NUMERIC(15,3),
    received_qty            NUMERIC(15,3) NOT NULL,
    accepted_qty            NUMERIC(15,3) NOT NULL,
    rejected_qty            NUMERIC(15,3) NOT NULL DEFAULT 0.000,
    invoiced_qty            NUMERIC(15,3) NOT NULL DEFAULT 0.000,
    unit_rate               NUMERIC(15,2) NOT NULL,
    moisture_percent        NUMERIC(6,3),
    foreign_matter_percent  NUMERIC(6,3),
    batch_number            VARCHAR(60)   NOT NULL,
    expiry_date             DATE,
    qc_line_status          VARCHAR(20)   NOT NULL DEFAULT 'PASSED',
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by              VARCHAR(120),
    updated_by              VARCHAR(120),
    version                 BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_grn_qty_valid CHECK (received_qty > 0 AND accepted_qty >= 0 AND rejected_qty >= 0 AND accepted_qty + rejected_qty = received_qty)
);

CREATE TABLE purchase_invoices (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID          NOT NULL REFERENCES tenants(id),
    invoice_no          VARCHAR(40)   NOT NULL,
    vendor_invoice_no   VARCHAR(60)   NOT NULL,
    invoice_date        DATE          NOT NULL,
    due_date            DATE          NOT NULL,
    vendor_id           UUID          NOT NULL REFERENCES farmers(id),
    po_id               UUID          REFERENCES purchase_orders(id),
    grn_id              UUID          REFERENCES goods_receipts(id),
    is_inter_state      BOOLEAN       NOT NULL DEFAULT FALSE,
    taxable_amount      NUMERIC(15,2) NOT NULL,
    cgst_amount         NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    sgst_amount         NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    igst_amount         NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    freight_amount      NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    other_charges       NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    total_amount        NUMERIC(15,2) NOT NULL,
    paid_amount         NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    status              VARCHAR(25)   NOT NULL DEFAULT 'POSTED',
    has_rate_discrepancy BOOLEAN      NOT NULL DEFAULT FALSE,
    journal_entry_id    UUID          REFERENCES journal_entries(id),
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_purchase_invoices_no UNIQUE (tenant_id, invoice_no)
);
CREATE INDEX idx_purchase_invoices_vendor ON purchase_invoices (tenant_id, vendor_id, invoice_date DESC);

CREATE TABLE purchase_invoice_lines (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID          NOT NULL REFERENCES tenants(id),
    invoice_id          UUID          NOT NULL REFERENCES purchase_invoices(id) ON DELETE CASCADE,
    grn_line_id         UUID          REFERENCES goods_receipt_lines(id),
    sku_id              UUID          NOT NULL REFERENCES skus(id),
    quantity            NUMERIC(15,3) NOT NULL,
    rate                NUMERIC(15,2) NOT NULL,
    taxable_amount      NUMERIC(15,2) NOT NULL,
    tax_rate_id         UUID          NOT NULL REFERENCES tax_rates(id),
    cgst_amount         NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    sgst_amount         NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    igst_amount         NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    line_total          NUMERIC(15,2) NOT NULL,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE stock_batches (
    id                    UUID PRIMARY KEY,
    tenant_id             UUID          NOT NULL REFERENCES tenants(id),
    batch_number          VARCHAR(60)   NOT NULL,
    sku_id                UUID          NOT NULL REFERENCES skus(id),
    warehouse_id          UUID          NOT NULL REFERENCES warehouses(id),
    storage_location_id   UUID          REFERENCES storage_locations(id),
    item_type             VARCHAR(30)   NOT NULL,
    source_type           VARCHAR(40)   NOT NULL,
    source_id             UUID,
    received_date         DATE          NOT NULL,
    mfg_date              DATE,
    expiry_date           DATE,
    initial_qty           NUMERIC(15,3) NOT NULL,
    remaining_qty         NUMERIC(15,3) NOT NULL,
    pack_count            INTEGER       NOT NULL DEFAULT 0,
    remaining_pack_count  INTEGER       NOT NULL DEFAULT 0,
    unit_cost             NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    moisture_percent      NUMERIC(6,3),
    quality_status        VARCHAR(20)   NOT NULL DEFAULT 'RELEASED',
    status                VARCHAR(20)   NOT NULL DEFAULT 'AVAILABLE',
    created_at            TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at            TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by            VARCHAR(120),
    updated_by            VARCHAR(120),
    version               BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_batch_qty_non_neg CHECK (remaining_qty >= 0 AND remaining_qty <= initial_qty)
);
CREATE INDEX idx_stock_batches_fifo ON stock_batches (tenant_id, sku_id, warehouse_id, status, received_date ASC, created_at ASC);

CREATE TABLE stock_transactions (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID          NOT NULL REFERENCES tenants(id),
    tx_no               VARCHAR(40)   NOT NULL,
    tx_date             DATE          NOT NULL,
    tx_type             VARCHAR(30)   NOT NULL,
    sku_id              UUID          NOT NULL REFERENCES skus(id),
    batch_id            UUID          NOT NULL REFERENCES stock_batches(id),
    warehouse_id        UUID          NOT NULL REFERENCES warehouses(id),
    storage_location_id UUID          REFERENCES storage_locations(id),
    inward_qty          NUMERIC(15,3) NOT NULL DEFAULT 0.000,
    outward_qty         NUMERIC(15,3) NOT NULL DEFAULT 0.000,
    balance_after       NUMERIC(15,3) NOT NULL,
    unit_cost           NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    total_value         NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    reference_type      VARCHAR(40),
    reference_id        UUID,
    remarks             VARCHAR(300),
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_stock_tx_no UNIQUE (tenant_id, tx_no)
);
CREATE INDEX idx_stock_tx_sku_date ON stock_transactions (tenant_id, sku_id, warehouse_id, tx_date DESC);

CREATE TABLE purchase_returns (
    id                UUID PRIMARY KEY,
    tenant_id         UUID          NOT NULL REFERENCES tenants(id),
    return_no         VARCHAR(40)   NOT NULL,
    return_date       DATE          NOT NULL,
    vendor_id         UUID          NOT NULL REFERENCES farmers(id),
    purchase_invoice_id UUID        REFERENCES purchase_invoices(id),
    warehouse_id      UUID          NOT NULL REFERENCES warehouses(id),
    total_amount      NUMERIC(15,2) NOT NULL,
    reason            VARCHAR(300)  NOT NULL,
    journal_entry_id  UUID          REFERENCES journal_entries(id),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by        VARCHAR(120),
    updated_by        VARCHAR(120),
    version           BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_purchase_returns_no UNIQUE (tenant_id, return_no)
);

CREATE TABLE purchase_return_lines (
    id              UUID PRIMARY KEY,
    tenant_id       UUID          NOT NULL REFERENCES tenants(id),
    return_id       UUID          NOT NULL REFERENCES purchase_returns(id) ON DELETE CASCADE,
    batch_id        UUID          NOT NULL REFERENCES stock_batches(id),
    sku_id          UUID          NOT NULL REFERENCES skus(id),
    quantity        NUMERIC(15,3) NOT NULL,
    unit_rate       NUMERIC(15,2) NOT NULL,
    tax_amount      NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    line_total      NUMERIC(15,2) NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by      VARCHAR(120),
    updated_by      VARCHAR(120),
    version         BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE stock_transfers (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID          NOT NULL REFERENCES tenants(id),
    transfer_no         VARCHAR(40)   NOT NULL,
    transfer_date       DATE          NOT NULL,
    sku_id              UUID          NOT NULL REFERENCES skus(id),
    source_batch_id     UUID          NOT NULL REFERENCES stock_batches(id),
    from_warehouse_id   UUID          NOT NULL REFERENCES warehouses(id),
    to_warehouse_id     UUID          NOT NULL REFERENCES warehouses(id),
    to_location_id      UUID          REFERENCES storage_locations(id),
    quantity            NUMERIC(15,3) NOT NULL,
    remarks             VARCHAR(300),
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_stock_transfers_no UNIQUE (tenant_id, transfer_no),
    CONSTRAINT chk_transfer_qty_pos CHECK (quantity > 0)
);

CREATE TABLE stock_adjustments (
    id                UUID PRIMARY KEY,
    tenant_id         UUID          NOT NULL REFERENCES tenants(id),
    adjustment_no     VARCHAR(40)   NOT NULL,
    adjustment_date   DATE          NOT NULL,
    batch_id          UUID          NOT NULL REFERENCES stock_batches(id),
    sku_id            UUID          NOT NULL REFERENCES skus(id),
    warehouse_id      UUID          NOT NULL REFERENCES warehouses(id),
    quantity_delta    NUMERIC(15,3) NOT NULL,
    reason            VARCHAR(300)  NOT NULL,
    status            VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
    approved_by       VARCHAR(120),
    approved_at       TIMESTAMPTZ,
    journal_entry_id  UUID          REFERENCES journal_entries(id),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by        VARCHAR(120),
    updated_by        VARCHAR(120),
    version           BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_stock_adjustments_no UNIQUE (tenant_id, adjustment_no)
);

CREATE TABLE vendor_payments (
    id                UUID PRIMARY KEY,
    tenant_id         UUID          NOT NULL REFERENCES tenants(id),
    payment_no        VARCHAR(40)   NOT NULL,
    payment_date      DATE          NOT NULL,
    vendor_id         UUID          NOT NULL REFERENCES farmers(id),
    payment_mode      VARCHAR(20)   NOT NULL,
    bank_account_id   UUID          NOT NULL REFERENCES ledger_accounts(id),
    reference_no      VARCHAR(80),
    amount            NUMERIC(15,2) NOT NULL,
    unallocated_amount NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    remarks           VARCHAR(300),
    journal_entry_id  UUID          REFERENCES journal_entries(id),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by        VARCHAR(120),
    updated_by        VARCHAR(120),
    version           BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_vendor_payments_no UNIQUE (tenant_id, payment_no),
    CONSTRAINT chk_vendor_payment_pos CHECK (amount > 0 AND unallocated_amount >= 0)
);

CREATE TABLE vendor_payment_allocations (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID          NOT NULL REFERENCES tenants(id),
    payment_id          UUID          NOT NULL REFERENCES vendor_payments(id) ON DELETE CASCADE,
    purchase_invoice_id UUID          NOT NULL REFERENCES purchase_invoices(id),
    allocated_amount    NUMERIC(15,2) NOT NULL,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT chk_vpa_pos CHECK (allocated_amount > 0)
);
