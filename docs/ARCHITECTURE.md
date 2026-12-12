# Shreshth Agro ERP — Architecture, UML & Sequence Diagrams (Phases 1–3)

This document visualizes everything currently implemented in the repository (`V1`–`V4`), how frontend screens talk to Spring Boot REST modules, how multi-tenancy and security work on every request, and how Procurement, FIFO Inventory, In-House Milling, Outsourced Job-Work, Approvals, and Double-Entry Accounting communicate.

---

## 1. System Mind Map (Implemented vs. Planned)

```mermaid
flowchart LR
    ERP["Shreshth Agro ERP"]

    ERP --> FE["Frontend - React 19 + Vite (:5173)"]
    ERP --> BE["Backend - Spring Boot 4.1.3 + Java 25 (:8080)"]
    ERP --> DB["PostgreSQL 17 + Flyway (V1 to V4)"]
    ERP --> ROADMAP["Upcoming Phases (Planned)"]

    FE --> FE_AUTH["Auth & Platform: Login, Tenant Settings, Users, Audit Log"]
    FE --> FE_MASTERS["Masters: Farmers/Vendors, Customers, Products & SKUs, BOMs, Warehouses, Units, Tax Rates, Price Lists"]
    FE --> FE_PROC["Procurement & AP: Procurement (Indents/PO/GRN/Invoices), Payables & Vendor Ledger"]
    FE --> FE_MFG["Inventory & Manufacturing: Overview, Stock Batches & Ledger, Production / Milling, Job-Work Outsourced"]
    FE --> FE_FIN["Finance & Governance: Accounting (COA/Journals/Trial Balance/Cashbook), Approvals Queue"]

    BE --> BE_SEC["Platform Core: JWT + Refresh Tokens, Argon2/BCrypt, RBAC, Rate Limit & Lockout, TenantFilter, AuditService, RFC 9457 ProblemDetail"]
    BE --> BE_MAST["Masters & BOM: /api/v1/masters/*, /api/v1/masters/boms, /api/v1/tenant, /api/v1/users"]
    BE --> BE_PROC["Procurement: Indents, POs, GRN & Moisture QC, Purchase Invoices, Vendor Payments & Returns"]
    BE --> BE_INV["Inventory Engine: Pessimistic-Locked FIFO & FEFO, Append-Only StockLedger, Transfers, Approval-Gated Adjustments"]
    BE --> BE_PROD["Production: Plan, FIFO Raw Issue, MassBalanceCalculator, Yield Alerts, Immutable Close & Adjustments"]
    BE --> BE_JW["Job-Work: Virtual Warehouse Challans, Return/Scrap/Loss Reconciliation, Job Charges"]
    BE --> BE_ACC["Accounting & Approvals: Auto System Accounts, Balanced Journals, Trial Balance, Cashbook, ApprovalLog"]

    DB --> M1["V1__baseline: tenants, users, refresh_tokens, audit_events, masters"]
    DB --> M2["V2__blueprint_masters_and_accounting: storage_locations, boms, ledger_accounts, journals, approval_logs"]
    DB --> M3["V3__procurement_and_inventory: indents, POs, GRNs, invoices, payments, stock_batches, stock_transactions"]
    DB --> M4["V4__manufacturing_and_jobwork: production_orders, issues, adjustments, QC, jobwork_orders, challans, receipts"]

    ROADMAP --> P4["Phase 4 (Next): In-House & Outsourced Packing + FG Inventory"]
    ROADMAP --> P5["Phase 5: Sales Orders, GST Invoices, Dispatch & Receivables"]
    ROADMAP --> P6["Phase 6: MIS Dashboard Charts & Excel/CSV/PDF Import-Export"]
    ROADMAP --> P7["Phase 7: CRM Pipeline & Customer Follow-Ups"]
    ROADMAP --> P8["Phase 8: Windows jpackage Installer, Scheduled Backup & Hardening"]
```

---

## 2. Core Domain UML Diagram (Implemented Entities)

```mermaid
classDiagram
    class BaseTenantEntity {
        +UUID id
        +UUID tenantId
        +Instant createdAt
        +Instant updatedAt
        +String createdBy
        +String updatedBy
        +Long version
    }

    class Tenant {
        +String code
        +String name
        +BigDecimal expectedYieldMin
        +BigDecimal expectedYieldMax
    }

    class Farmer {
        +String code
        +String name
        +VendorType vendorType
        +BigDecimal openingBalance
    }

    class Product {
        +String code
        +String name
        +ProductCategory category
        +ItemType itemType
    }

    class Sku {
        +String code
        +BigDecimal packWeightKg
        +BigDecimal reorderLevelQty
    }

    class Bom {
        +String bomCode
        +BomType bomType
        +BigDecimal expectedYieldPercent
    }

    class Warehouse {
        +String code
        +WarehouseType warehouseType
        +BigDecimal capacityKg
    }

    class PurchaseOrder {
        +String poNo
        +LocalDate poDate
        +String status
        +BigDecimal totalAmount
    }

    class GoodsReceipt {
        +String grnNo
        +String weighbridgeSlipNo
        +String qcStatus
        +String status
    }

    class PurchaseInvoice {
        +String invoiceNo
        +BigDecimal totalAmount
        +BigDecimal paidAmount
        +boolean hasRateDiscrepancy
    }

    class StockBatch {
        +String batchNumber
        +ItemType itemType
        +BigDecimal initialQty
        +BigDecimal remainingQty
        +BigDecimal unitCost
        +QualityStatus qualityStatus
        +BatchStatus status
    }

    class StockTransaction {
        +String txNo
        +StockTxType txType
        +BigDecimal inwardQty
        +BigDecimal outwardQty
        +BigDecimal balanceAfter
    }

    class ProductionOrder {
        +String batchNumber
        +BigDecimal actualInputKg
        +BigDecimal flourOutputKg
        +BigDecimal branOutputKg
        +BigDecimal wastageKg
        +BigDecimal yieldPercent
        +boolean yieldAlert
        +String status
    }

    class ProductionAdjustment {
        +String adjustmentNo
        +BigDecimal flourDeltaKg
        +BigDecimal branDeltaKg
        +String reason
    }

    class JobWorkOrder {
        +String orderNo
        +BigDecimal sentKg
        +BigDecimal receivedOutputKg
        +BigDecimal returnedScrapKg
        +BigDecimal processLossKg
        +BigDecimal totalCharges
        +String status
    }

    class JournalEntry {
        +String entryNo
        +String sourceType
        +UUID sourceId
    }

    class JournalLine {
        +BigDecimal debitAmount
        +BigDecimal creditAmount
    }

    class ApprovalLog {
        +ApprovalType approvalType
        +ApprovalStatus status
        +UUID referenceId
    }

    BaseTenantEntity <|-- Farmer
    BaseTenantEntity <|-- Product
    BaseTenantEntity <|-- Sku
    BaseTenantEntity <|-- Bom
    BaseTenantEntity <|-- Warehouse
    BaseTenantEntity <|-- PurchaseOrder
    BaseTenantEntity <|-- GoodsReceipt
    BaseTenantEntity <|-- PurchaseInvoice
    BaseTenantEntity <|-- StockBatch
    BaseTenantEntity <|-- StockTransaction
    BaseTenantEntity <|-- ProductionOrder
    BaseTenantEntity <|-- ProductionAdjustment
    BaseTenantEntity <|-- JobWorkOrder
    BaseTenantEntity <|-- JournalEntry
    BaseTenantEntity <|-- ApprovalLog

    Product "1" --> "*" Sku : has SKUs
    Product "1" --> "*" Bom : defines recipes
    PurchaseOrder "*" --> "1" Farmer : vendor
    GoodsReceipt "*" --> "0..1" PurchaseOrder : fulfills
    GoodsReceipt "*" --> "1" Warehouse : receives into
    GoodsReceipt "1" --> "*" StockBatch : creates RELEASED/HOLD lots
    PurchaseInvoice "*" --> "1" Farmer : bills
    PurchaseInvoice "0..1" --> "1" JournalEntry : posts GL
    StockBatch "*" --> "1" Sku : tracks
    StockBatch "*" --> "1" Warehouse : stored in
    StockTransaction "*" --> "1" StockBatch : append-only ledger
    ProductionOrder "*" --> "1" Sku : input/output/byproduct
    ProductionOrder "1" --> "*" ProductionAdjustment : immutable post-close
    ProductionOrder "0..2" --> "0..1" JournalEntry : issue & close WIP GL
    JobWorkOrder "*" --> "1" Farmer : job worker
    JobWorkOrder "*" --> "1" Warehouse : VIRTUAL_JOB_WORKER
    JournalEntry "1" *-- "*" JournalLine : balanced Dr == Cr
```

---

## 3. Request Lifecycle, Security & Multi-Tenancy Sequence

```mermaid
sequenceDiagram
    actor User
    participant UI as React UI + TanStack Query
    participant API as apiFetch (frontend/src/lib/api.ts)
    participant CID as CorrelationIdFilter
    participant JWT as JwtAuthenticationFilter
    participant TC as TenantContext (ThreadLocal)
    participant CTRL as REST Controller (@PreAuthorize)
    participant TX as TenantAwareJpaTransactionManager
    participant DB as PostgreSQL 17
    participant ERR as GlobalExceptionHandler

    User->>UI: Action in browser
    UI->>API: apiFetch("/api/v1/...") with Bearer Access JWT
    API->>CID: HTTP Request
    CID->>CID: Set X-Correlation-Id in MDC
    CID->>JWT: Forward filter chain
    JWT->>JWT: JwtService.parseAndValidate(token)
    JWT->>TC: TenantContext.setTenantId(principal.tenantId)
    JWT->>JWT: Set SecurityContext ROLE_<Role>
    JWT->>CTRL: Invoke endpoint

    alt Role unauthorized
        CTRL-->>ERR: AccessDeniedException
        ERR-->>API: 403 ProblemDetail (RFC 9457)
    else Access Token Expired (401)
        API->>API: POST /api/v1/auth/refresh (single-flight lock)
        API->>CTRL: Retry request with fresh Access JWT
    else Authorized
        CTRL->>TX: Start @Transactional Service Method
        TX->>TX: Enable Hibernate tenantFilter (tenant_id = :tenantId)
        TX->>DB: Parameterized SQL + Pessimistic Locks
        DB-->>TX: Filtered tenant rows only
        TX->>DB: Insert AuditEvent (old/new JSONB) & commit
        CTRL-->>API: 200 / 201 JSON DTO
    end

    JWT->>TC: finally TenantContext.clear() & SecurityContext.clear()
```

---

## 4. End-to-End Business Communication Sequence (Procurement to Milling & Job-Work)

```mermaid
sequenceDiagram
    actor Ops as Purchase / Store / Production User
    participant Proc as Procurement & GRN Services
    participant Inv as InventoryService (FIFO & Ledger)
    participant Prod as ProductionService & MassBalanceCalculator
    participant JW as JobWorkService
    participant App as ApprovalService
    participant Acc as AccountingService (Double-Entry GL)

    rect rgb(235, 245, 255)
        Note over Ops,Acc: Step 1 - Procurement & Quality-Gated Receipt
        Ops->>Proc: POST /api/v1/procurement/orders & approve
        Ops->>Proc: POST /api/v1/procurement/grns (weighbridge bags & moisture)
        Ops->>Proc: POST /api/v1/procurement/grns/{id}/post (PASSED or HOLD)
        Proc->>Inv: receiveBatch(..., QualityStatus.RELEASED or HOLD)
        Inv->>Inv: Append StockTransaction (PURCHASE_GRN)
        Ops->>Proc: POST /api/v1/procurement/invoices
        Proc->>Acc: Dr RAW_MATERIAL_INVENTORY + INPUT_GST / Cr VENDOR_PAYABLE
        opt Invoice rate > PO rate
            Proc->>App: Create RATE_DISCREPANCY ApprovalLog
        end
    end

    rect rgb(240, 253, 244)
        Note over Ops,Acc: Step 2 - In-House Milling & Mass Balance
        Ops->>Prod: POST /api/v1/production/orders (plan batch)
        Ops->>Prod: POST /api/v1/production/orders/{id}/issue
        Prod->>Inv: consumeFifo(inputSku, sourceWarehouse, qty)
        Inv-->>Prod: Consumed batch slices + FIFO costs
        Prod->>Acc: Dr WIP_INVENTORY / Cr RAW_MATERIAL_INVENTORY
        Ops->>Prod: POST /api/v1/production/orders/{id}/qc
        Ops->>Prod: POST /api/v1/production/orders/{id}/close (flourKg, branKg)
        Prod->>Prod: MassBalanceCalculator checks output <= input & computes wastageKg + yield%
        Prod->>Inv: receiveBatch(bulk flour) + receiveBatch(bran)
        Prod->>Acc: Dr BULK_FG + BYPRODUCT / Cr WIP_INVENTORY + DIRECT_COST
        opt yield% outside tenant expectedYieldMin..expectedYieldMax
            Prod->>App: Create PRODUCTION_LOSS_OVERRIDE ApprovalLog (yieldAlert=true)
        end
        opt Post-close correction needed (CLOSED batch is immutable)
            Ops->>Prod: POST /api/v1/production/orders/{id}/adjustments
            Prod->>Inv: Append PRODUCTION_ADJUSTMENT stock delta
            Prod->>Acc: Dr/Cr BULK_FG vs INVENTORY_ADJUSTMENT
        end
    end

    rect rgb(255, 247, 237)
        Note over Ops,Acc: Step 3 - Outsourced Job-Work Processing
        Ops->>JW: POST /api/v1/jobwork/orders (Job Worker + VIRTUAL_JOB_WORKER wh)
        Ops->>JW: POST /api/v1/jobwork/orders/{id}/issue
        JW->>Inv: consumeFifo(rawWh) + receiveBatch("-JW" lot in VIRTUAL_JOB_WORKER)
        Ops->>JW: POST /api/v1/jobwork/orders/{id}/receive (output, scrap, rejected, loss)
        JW->>Inv: consumeFifo(virtualWh) + receiveBatch(bulkWh, branWh)
        JW->>Acc: Dr BULK_FG_INVENTORY / Cr RAW_MATERIAL_INVENTORY + VENDOR_PAYABLE (job charges)
    end
```
