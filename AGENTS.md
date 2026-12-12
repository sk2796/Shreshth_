# Shreshth Agro ERP — Project Memory & Engineering Rules

## Stack & Verification Commands
- **Backend**: Java 25 LTS (`/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home`), Spring Boot 4.1.3 (Hibernate 7, Jackson 3 `tools.jackson`), PostgreSQL 17 + Flyway, Maven Wrapper `./mvnw`, Testcontainers 2.0.5 (`postgres:17-alpine`).
  - Always set `JAVA_HOME=/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home` and clear Eclipse JDT LS artifacts before Maven verify:
    `rm -rf backend/target && cd backend && JAVA_HOME=/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home ./mvnw verify`
- **Frontend**: React 19, TypeScript 5.8, Vite 6.4 (`:5173`, proxies `/api` -> `:8080`), Tailwind CSS v4, TanStack Query v5, React Router v7, `react-hook-form` + `zod`, Vitest 3.
  - Verify command: `cd frontend && npm test && npm run build`
- **UI & Validation Conventions**:
  - `DataTable` requires `caption` prop and provides a built-in search bar (`searchable = true`).
  - `FormField` uses a render-prop child `(id, describedBy) => <TextInput id={id} ... />`; boolean fields use `ToggleSwitch`; `ModalDialog` uses native `<dialog>` centered via `margin: auto`.
  - Mobile numbers enforce exact 10-digit format (`^[0-9]{10}$`) and per-tenant uniqueness (`FarmerService`, `CustomerService`).
  - SKUs carry a `sellable` boolean flag (`V9`); only active, sellable SKUs appear in customer sales/invoicing flows.
- **Local Runtime**:
  - Postgres container: `docker compose --env-file .env.example up -d postgres` (`localhost:5432`, DB `shreshth_erp`, user `shreshth`)
  - Demo login (`APP_SEED_ENABLED=true`): Tenant `SHRESHTH` (also `AARAV`), Username `admin` (or `purchase`/`storekeeper`/`production`/`packaging`/`sales`/`dispatch`/`accounts`/`viewer`), Password `Password@123`.

## Non-Negotiable Domain & Architecture Invariants
- **BigDecimal Only**: Scale 3 (`WEIGHT_SCALE` / `PERCENT_SCALE`) for weights, pack counts, percentages; scale 2 (`MONEY_SCALE`) for currency (`ScaleConstants`). Never use `double` or `float`.
- **Mass Balance & Packaging Reconciliation**:
  - Milling (`MassBalanceCalculator`): `wastage_kg = actual_input_kg - flour_kg - byproduct_kg` (system-computed, never user-entered); reject `output > input`; flag `yieldAlert` outside tenant `expectedYieldMin..expectedYieldMax` (`PRODUCTION_LOSS_OVERRIDE`).
  - Closed production batches (`CLOSED`) are immutable; post-close edits must go through `ProductionAdjustment`.
  - Packing (`PackingReconciler`): `packed_equivalent_kg + remaining_bulk_kg <= bulk_issued_kg`; flag `lossAlert` above `1.500%` (`PACKAGING_LOSS_OVERRIDE`); packaging consumables must satisfy `used + returned + damaged == issued` exactly.
- **Inventory & Accounting**:
  - Stock on hand is batch-tracked (`StockBatch`, FEFO/FIFO via pessimistic locks `PESSIMISTIC_WRITE`) with append-only `StockTransaction` ledger. `StockBatch.unitCost` is always **cost per kg** (`remainingQty * unitCost = stockValue`).
  - `HOLD` / `REJECTED` batches are strictly blocked from consumption or dispatch.
  - Double-entry GL (`AccountingService`) enforces `totalDebit == totalCredit > 0` on every journal.
- **Multi-Tenancy & Audit**:
  - All tenant tables extend `BaseTenantEntity` (`@FilterDef` `tenantFilter` with `applyToLoadByKey = true`), automatically enabled by `TenantAwareJpaTransactionManager` from `TenantContext` (populated by `JwtAuthenticationFilter`).
  - Never run one `@Transactional` block across multiple tenants while switching `TenantContext` (use `TransactionTemplate` per tenant, as in `DemoDataSeeder`).
  - `AuditService.toJson` always serializes via `jsonMapper.writeValueAsString` for PostgreSQL `jsonb`.

## Implemented Database Schema (Flyway V1–V9)
- `V1__baseline`: `tenants`, `users`, `refresh_tokens`, `audit_events`, `units`, `tax_rates`, `warehouses`, `farmers`, `customers`, `products`, `skus`, `price_lists`, `price_list_items`
- `V2__blueprint_masters_and_accounting`: `storage_locations`, `boms`, `bom_components`, `approval_logs`, `document_attachments`, `ledger_accounts`, `journal_entries`, `journal_lines`, `tax_transactions`
- `V3__procurement_and_inventory`: `purchase_indents`, `purchase_indent_lines`, `purchase_orders`, `purchase_order_lines`, `goods_receipts`, `goods_receipt_lines`, `purchase_invoices`, `purchase_invoice_lines`, `stock_batches`, `stock_transactions`, `purchase_returns`, `purchase_return_lines`, `stock_transfers`, `stock_adjustments`, `vendor_payments`, `vendor_payment_allocations`
- `V4__manufacturing_and_jobwork`: `production_orders`, `production_material_issues`, `production_adjustments`, `production_quality_checks`, `jobwork_orders`, `jobwork_material_issues`, `jobwork_receipts`
- `V5__packaging_and_finished_goods`: `packing_orders`, `packing_material_issues`, `packaging_jobwork_orders`, `packaging_jobwork_issues`, `packaging_jobwork_receipts`
- `V6__sales_dispatch_and_receivables`: `quotations`, `quotation_lines`, `sales_orders`, `sales_order_lines`, `delivery_challans`, `delivery_challan_lines`, `sales_invoices`, `sales_invoice_lines`, `sales_credit_notes`, `sales_credit_note_lines`, `customer_receipts`, `customer_receipt_allocations`
- `V7__crm_leads_and_pipeline`: `crm_leads`, `crm_interactions`
- `V8__platform_backups_and_sync`: `platform_backups`, `platform_sync_runs`
- `V9__sku_sellable_flag`: `skus.sellable` boolean column

## Implemented Module & Route Map
| Domain | Backend Package & Base Endpoint | Frontend Route & Page |
| :--- | :--- | :--- |
| Auth & Users | `auth` (`/api/v1/auth`, `/api/v1/users`) | `/login`, `/settings/users` (`LoginPage`, `UsersPage`) |
| Tenant & Audit | `tenant` (`/api/v1/tenant`), `audit` (`/api/v1/audit-events`) | `/settings/tenant`, `/audit` |
| Masters & BOM | `masters` (`/api/v1/masters/*`), `boms` (`/api/v1/masters/boms`) | `/masters/{farmers,customers,products,boms,warehouses,units,tax-rates,price-lists}` |
| Procurement & AP | `procurement` (`/api/v1/procurement/{indents,orders,grns,invoices,returns,payments,discrepancies}`) | `/procurement`, `/payables` (`ProcurementPage`, `PayablesPage`) |
| Inventory & FG | `inventory` (`/api/v1/inventory/{summary,finished-goods,batches,ledger,transfers,adjustments}`), `packing.BatchTraceabilityController` (`/api/v1/inventory/batches/{id}/traceability`) | `/inventory`, `/finished-goods` (`InventoryPage`, `FinishedGoodsPage`) |
| Production (Milling) | `production` (`/api/v1/production/orders`) | `/production` (`ProductionPage`) |
| Job-Work (Milling) | `jobwork` (`/api/v1/jobwork/orders`) | `/jobwork` (`JobWorkPage`) |
| Packing (In-House) | `packing` (`/api/v1/packing/orders`) | `/packing` (`PackingPage`) |
| Packing Job-Work | `packagingjobwork` (`/api/v1/packaging-jobwork/orders`) | `/packaging-jobwork` (`PackagingJobWorkPage`) |
| Sales & Receivables | `sales` (`/api/v1/sales/{quotations,orders,challans,invoices,credit-notes,receipts,customers/*/ledger,receivables/ageing}`) | `/sales`, `/receivables` (`SalesPage`, `ReceivablesPage`) |
| CRM & Pipeline | `crm` (`/api/v1/crm/{leads,interactions,follow-ups,customers/*/360}`) | `/crm` (`CrmPage`) |
| MIS & Import-Export | `analytics` (`/api/v1/analytics/dashboard`, `/api/v1/reports/*`), `importexport` (`/api/v1/import-export/*`) | `/` (`OverviewPage`), `/reports` (`ReportsPage`) |
| Accounting & Approvals | `accounting` (`/api/v1/accounting`), `approvals` (`/api/v1/approvals`) | `/accounting`, `/approvals` (`AccountingPage`, `ApprovalsPage`) |
| Platform & Sync | `platform` (`/api/v1/platform/{backups,sync}`) | `/settings/backup-sync` (`BackupSyncPage`) |

Architecture diagrams: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Full spec: `Shreshth_Agro_ERP_Conversation_and_Blueprint.pdf`.

## Phase Delivery Status & Workflow
- **Phase 1**: Skeleton, Security, Multi-Tenancy, Audit, Masters (`V1`–`V2`) — **Done**
- **Phase 2**: Procurement, GRN QC, FIFO Inventory, Accounting, Approvals (`V2`–`V3`) — **Done**
- **Phase 3**: In-House Milling Mass Balance, Yield Alerts & Outsourced Job-Work (`V4`) — **Done**
- **Phase 4**: In-House & Outsourced Packaging + Dual-Unit Finished Goods & Traceability (`V5`) — **Done**
- **Phase 5**: Sales, GST Invoicing (PDF), Dispatch, Credit Control & Receivables (`V6`) — **Done**
- **Phase 6**: MIS Dashboard Charts & Excel/CSV/PDF Import-Export — **Done**
- **Phase 7**: CRM Leads, Interactions, Follow-Ups & Pipeline (`V7`) — **Done**
- **Phase 8**: Windows `jpackage` Desktop Installer (`.github/workflows/windows-installer.yml`), Embedded PG Backup/Restore, Offline-First Cloud Sync & Hardening (`V8`–`V9`) — **Done**

Always: propose phase plan & wait for approval -> implement -> verify backend (`./mvnw verify`) + frontend (`npm test && npm run build`) -> update `AGENTS.md` (and refresh local knowledge graph if configured) -> summarize results.
