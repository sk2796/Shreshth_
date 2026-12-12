import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { AlertTriangle, Boxes, IndianRupee, ShieldCheck, TrendingUp } from 'lucide-react';
import { apiFetch } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { DashboardDto, TenantDto } from '../types/erp';

export function OverviewPage() {
  const { user } = useAuth();

  const tenantQuery = useQuery({
    queryKey: ['tenant'],
    queryFn: () => apiFetch<TenantDto>('/tenant'),
  });

  const dashQuery = useQuery({
    queryKey: ['mis-dashboard'],
    queryFn: () => apiFetch<DashboardDto>('/analytics/dashboard'),
  });

  const d = dashQuery.data;

  const kpis = [
    { label: 'Raw Grain & Dal Stock', value: d ? `${d.rawStockKg} kg` : '—', sub: 'FIFO Batches', to: '/inventory', icon: Boxes },
    { label: 'Packed FG Stock', value: d ? `${d.packedFgPacks} packs` : '—', sub: d ? `${d.packedFgKg} kg · ₹${d.totalStockValue}` : '', to: '/finished-goods', icon: TrendingUp },
    { label: 'Sales / Collections', value: d ? `₹${d.totalSalesRevenue}` : '—', sub: d ? `Collected ₹${d.totalCollections}` : '', to: '/sales', icon: IndianRupee },
    { label: 'Receivables / Payables', value: d ? `₹${d.receivablesOutstanding}` : '—', sub: d ? `AP Due ₹${d.payablesOutstanding}` : '', to: '/receivables', icon: IndianRupee },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">
            {tenantQuery.data?.name ?? user?.tenantName}
          </h1>
          <p className="text-sm text-[var(--text-muted)]">
            Live Factory MIS: Milling Yield, Stock Valuation, Sales vs Collections &amp; Operational Alerts
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {d && (d.reorderAlertsCount > 0 || d.pendingApprovalsCount > 0 || d.yieldAlertsCount > 0) && (
            <Link to="/approvals" className="inline-flex items-center gap-1.5 rounded-lg bg-amber-500/15 px-3 py-1.5 text-xs font-medium text-amber-700 dark:text-amber-300">
              <AlertTriangle className="h-4 w-4" aria-hidden="true" />
              {d.pendingApprovalsCount} Approvals · {d.reorderAlertsCount} Low Stock · {d.yieldAlertsCount} Yield Alerts
            </Link>
          )}
          {tenantQuery.data && (
            <div className="inline-flex items-center gap-2 rounded-lg border border-[var(--border)] bg-[var(--surface)] px-3 py-1.5 text-xs">
              <ShieldCheck className="h-4 w-4 text-[var(--success)]" aria-hidden="true" />
              <span>
                Target Yield: <strong className="tabular-nums">{tenantQuery.data.expectedYieldMin}% – {tenantQuery.data.expectedYieldMax}%</strong>
              </span>
            </div>
          )}
        </div>
      </div>

      <section aria-label="Operational KPIs" className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {kpis.map(({ label, value, sub, to, icon: Icon }) => (
          <Link
            key={to}
            to={to}
            className="flex items-center justify-between rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4 transition hover:border-[var(--accent)]"
          >
            <div>
              <p className="text-xs font-medium text-[var(--text-muted)]">{label}</p>
              <p className="mt-1 text-xl font-semibold tabular-nums">{value}</p>
              {sub && <p className="mt-0.5 text-[11px] text-[var(--text-muted)]">{sub}</p>}
            </div>
            <span className="inline-flex h-10 w-10 items-center justify-center rounded-lg bg-[var(--surface-muted)] text-[var(--accent)]">
              <Icon className="h-5 w-5" aria-hidden="true" />
            </span>
          </Link>
        ))}
      </section>

      <div className="grid gap-4 lg:grid-cols-2">
        <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5">
          <h2 className="text-sm font-semibold">Milling Yield % &amp; Wastage by Batch</h2>
          <p className="text-xs text-[var(--text-muted)]">System-computed yield and wastage across closed batches</p>
          <div className="mt-4 space-y-2.5">
            {(d?.yieldTrend ?? []).length === 0 && <p className="text-xs text-[var(--text-muted)]">No closed milling batches yet.</p>}
            {(d?.yieldTrend ?? []).map((b) => {
              const pct = Math.min(100, Math.max(0, Number(b.yieldPercent)));
              return (
                <div key={b.batchNumber} className="space-y-1 text-xs">
                  <div className="flex justify-between font-mono">
                    <span>{b.batchNumber} ({b.productionDate})</span>
                    <span className={b.yieldAlert ? 'font-semibold text-amber-600 dark:text-amber-400' : ''}>
                      {b.yieldPercent}% · Waste {b.wastageKg} kg
                    </span>
                  </div>
                  <div className="h-2.5 w-full overflow-hidden rounded-full bg-[var(--surface-muted)]">
                    <div
                      className={`h-full rounded-full ${b.yieldAlert ? 'bg-amber-500' : 'bg-[var(--accent)]'}`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </section>

        <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5">
          <h2 className="text-sm font-semibold">Inventory Class Valuation Split</h2>
          <p className="text-xs text-[var(--text-muted)]">Raw Material, Packaging, Bulk Semi-Finished, and Packed FG</p>
          <div className="mt-4 space-y-2.5">
            {(d?.stockSplit ?? []).map((s) => (
              <div key={s.itemType} className="flex items-center justify-between rounded-lg border border-[var(--border)] px-3 py-2 text-xs">
                <div>
                  <div className="font-medium">{s.itemType}</div>
                  <div className="text-[var(--text-muted)]">{s.qtyKg} kg {s.packs > 0 ? `(${s.packs} packs)` : ''}</div>
                </div>
                <div className="font-mono font-semibold">₹{s.stockValue}</div>
              </div>
            ))}
          </div>
        </section>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5">
          <h2 className="text-sm font-semibold">Top Customers (Invoiced Revenue)</h2>
          <div className="mt-3 space-y-2">
            {(d?.topCustomers ?? []).length === 0 && <p className="text-xs text-[var(--text-muted)]">No sales invoices yet.</p>}
            {(d?.topCustomers ?? []).map((c) => (
              <div key={c.partyId} className="flex items-center justify-between text-xs">
                <span>{c.name} <span className="text-[var(--text-muted)]">({c.documentCount} inv)</span></span>
                <span className="font-mono font-medium">₹{c.totalAmount}</span>
              </div>
            ))}
          </div>
        </section>

        <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5">
          <h2 className="text-sm font-semibold">Top Suppliers &amp; Farmers (Procurement)</h2>
          <div className="mt-3 space-y-2">
            {(d?.topSuppliers ?? []).length === 0 && <p className="text-xs text-[var(--text-muted)]">No purchase invoices yet.</p>}
            {(d?.topSuppliers ?? []).map((s) => (
              <div key={s.partyId} className="flex items-center justify-between text-xs">
                <span>{s.name} <span className="text-[var(--text-muted)]">({s.documentCount} bills)</span></span>
                <span className="font-mono font-medium">₹{s.totalAmount}</span>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
}
