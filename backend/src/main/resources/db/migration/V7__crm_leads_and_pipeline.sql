-- Phase 7: CRM Leads, Pipeline Stages, Interactions & Follow-Up Reminders

CREATE TABLE crm_leads (
    id                      UUID PRIMARY KEY,
    tenant_id               UUID          NOT NULL REFERENCES tenants(id),
    lead_code               VARCHAR(40)   NOT NULL,
    company_name            VARCHAR(180)  NOT NULL,
    contact_person          VARCHAR(140)  NOT NULL,
    phone                   VARCHAR(20)   NOT NULL,
    email                   VARCHAR(160),
    city                    VARCHAR(100),
    territory               VARCHAR(100),
    state_code              VARCHAR(2),
    gstin                   VARCHAR(15),
    source                  VARCHAR(30)   NOT NULL DEFAULT 'FIELD_VISIT',
    stage                   VARCHAR(30)   NOT NULL DEFAULT 'NEW',
    expected_monthly_kg     NUMERIC(15,3) NOT NULL DEFAULT 0.000,
    expected_monthly_value  NUMERIC(15,2) NOT NULL DEFAULT 0.00,
    owner_username          VARCHAR(120),
    next_follow_up_date     DATE,
    converted_customer_id   UUID          REFERENCES customers(id),
    converted_at            TIMESTAMPTZ,
    notes                   VARCHAR(500),
    created_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    created_by              VARCHAR(120),
    updated_by              VARCHAR(120),
    version                 BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_crm_leads_code UNIQUE (tenant_id, lead_code)
);
CREATE INDEX idx_crm_leads_stage ON crm_leads (tenant_id, stage, next_follow_up_date);

CREATE TABLE crm_interactions (
    id                  UUID PRIMARY KEY,
    tenant_id           UUID         NOT NULL REFERENCES tenants(id),
    lead_id             UUID         REFERENCES crm_leads(id) ON DELETE CASCADE,
    customer_id         UUID         REFERENCES customers(id) ON DELETE CASCADE,
    interaction_type    VARCHAR(30)  NOT NULL,
    interaction_date    DATE         NOT NULL,
    summary             VARCHAR(400) NOT NULL,
    outcome             VARCHAR(200),
    next_follow_up_date DATE,
    logged_by           VARCHAR(120) NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    created_by          VARCHAR(120),
    updated_by          VARCHAR(120),
    version             BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_crm_interaction_target CHECK (lead_id IS NOT NULL OR customer_id IS NOT NULL)
);
CREATE INDEX idx_crm_interactions_tenant_date ON crm_interactions (tenant_id, interaction_date DESC);
CREATE INDEX idx_crm_interactions_followup ON crm_interactions (tenant_id, next_follow_up_date);
