import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { AlertTriangle, CheckCircle2, Clock, GitBranch } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type {
  BatchTraceabilityDto,
  FinishedGoodsStockRow,
  PageResponse,
  StockBatchDto,
} from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';

export function FinishedGoodsPage() {
  const { hasAnyRole } = useAuth();
  const canRelease = hasAnyRole('ADMIN', 'PACKAGING', 'STOREKEEPER', 'PRODUCTION');
  const qc = useQueryClient();
  const [tab, setTab] = useState<'packed' | 'bulk' | 'batches' | 'expiring'>('packed');
  const [traceBatchId, setTraceBatchId] = useState<string | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const fgQuery = useQuery({
    queryKey: ['fg-summary'],
    queryFn: () => apiFetch<FinishedGoodsStockRow[]>('/inventory/finished-goods'),
  });
  const packedBatchesQuery = useQuery({
    queryKey: ['fg-batches-packed'],
    queryFn: () => apiFetch<PageResponse<StockBatchDto>>('/inventory/batches?itemType=FINISHED_GOOD&size=50'),
  });
  const expiringQuery = useQuery({
    queryKey: ['fg-batches-expiring'],
    queryFn: () => apiFetch<PageResponse<StockBatchDto>>('/inventory/batches/expiring?withinDays=120&size=50'),
  });
  const traceQuery = useQuery({
    queryKey: ['batch-trace', traceBatchId],
    queryFn: () => apiFetch<BatchTraceabilityDto>(`/inventory/batches/${traceBatchId}/traceability`),
    enabled: Boolean(traceBatchId),
  });

  const releaseMut = useMutation({
    mutationFn: (id: string) => apiFetch(`/inventory/batches/${id}/quality`, {
      method: 'POST',
      body: JSON.stringify({ qualityStatus: 'PASSED', remarks: 'QC cleared for sale' }),
    }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['fg-summary'] });
      qc.invalidateQueries({ queryKey: ['fg-batches-packed'] });
      qc.invalidateQueries({ queryKey: ['fg-batches-expiring'] });
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'QC update failed'),
  });

  const fgRows = fgQuery.data ?? [];
  const packedRows = fgRows.filter((r) => r.itemType === 'FINISHED_GOOD');
  const bulkRows = fgRows.filter((r) => r.itemType === 'SEMI_FINISHED');

  const fgCols: ColumnDef<FinishedGoodsStockRow>[] = [
    { key: 'sku', header: 'SKU', render: (r) => <span className="font-mono text-xs font-medium">{r.skuCode}</span> },
    { key: 'name', header: 'Product', render: (r) => `${r.skuName} (${r.packWeightKg} kg)` },
    { key: 'wh', header: 'Warehouse', render: (r) => r.warehouseCode },
    { key: 'packs', header: 'Sellable Packs', align: 'right', render: (r) => <span className="font-mono font-semibold">{r.releasedPacks}</span> },
    { key: 'kg', header: 'Sellable Weight (kg)', align: 'right', render: (r) => <span className="font-mono">{r.releasedQtyKg}</span> },
    {
      key: 'hold', header: 'On Hold', align: 'right',
      render: (r) => Number(r.holdQtyKg) > 0 ? <span className="text-amber-600 dark:text-amber-400">{r.holdPacks} ({r.holdQtyKg} kg)</span> : '0',
    },
    { key: 'val', header: 'Value (₹)', align: 'right', render: (r) => r.stockValue },
    {
      key: 'exp', header: 'Nearest Expiry (FEFO)',
      render: (r) => r.nearestExpiryDate ? `${r.nearestExpiryDate} (${r.daysToNearestExpiry}d)` : '—',
    },
    {
      key: 'alert', header: 'Reorder',
      render: (r) => r.belowReorder
        ? <span className="inline-flex items-center gap-1 rounded bg-amber-500/20 px-2 py-0.5 text-xs font-medium text-amber-700 dark:text-amber-300"><AlertTriangle className="h-3 w-3" /> Below {r.reorderLevelQty}</span>
        : 'OK',
    },
  ];

  const batchCols: ColumnDef<StockBatchDto>[] = [
    { key: 'batch', header: 'Batch No', render: (r) => <span className="font-mono text-xs font-medium">{r.batchNumber}</span> },
    { key: 'sku', header: 'SKU', render: (r) => `${r.skuCode} — ${r.skuName}` },
    { key: 'wh', header: 'Warehouse', render: (r) => r.warehouseCode },
    { key: 'packs', header: 'Packs Rem / Init', align: 'right', render: (r) => <span className="font-mono font-medium">{r.remainingPackCount} / {r.packCount}</span> },
    { key: 'kg', header: 'Weight (kg)', align: 'right', render: (r) => `${r.remainingQty} / ${r.initialQty}` },
    { key: 'mfg', header: 'Mfg / Expiry', render: (r) => `${r.mfgDate ?? '—'} → ${r.expiryDate ?? '—'}` },
    { key: 'qc', header: 'QC / Status', render: (r) => `${r.qualityStatus} / ${r.status}` },
    {
      key: 'act', header: 'Actions', align: 'right',
      render: (r) => (
        <div className="flex justify-end gap-1.5">
          <button
            type="button"
            onClick={() => setTraceBatchId(r.id)}
            className="inline-flex items-center gap-1 rounded border border-[var(--border)] px-2 py-1 text-xs"
          >
            <GitBranch className="h-3 w-3" /> Trace
          </button>
          {canRelease && r.qualityStatus === 'HOLD' && (
            <button
              type="button"
              onClick={() => releaseMut.mutate(r.id)}
              className="inline-flex items-center gap-1 rounded bg-emerald-600 px-2 py-1 text-xs text-white"
            >
              <CheckCircle2 className="h-3 w-3" /> Release
            </button>
          )}
        </div>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-lg font-semibold">Finished Goods Inventory &amp; Traceability</h1>
          <p className="text-xs text-[var(--text-muted)]">
            Dual-unit stock (packets + kg), Bulk Semi-Finished vs Packed FG separation, FEFO expiry watch, reorder alerts, and batch lineage.
          </p>
        </div>
      </div>

      {errMsg && <p className="rounded-lg bg-[var(--danger)]/10 px-3 py-2 text-sm text-[var(--danger)]">{errMsg}</p>}

      <div className="flex flex-wrap gap-2 border-b border-[var(--border)] pb-2">
        {([
          ['packed', `Packed Retail FG (${packedRows.length})`],
          ['bulk', `Bulk Semi-Finished (${bulkRows.length})`],
          ['batches', 'Packed FG Batches (FEFO & Trace)'],
          ['expiring', 'Expiring Watch (120d)'],
        ] as const).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setTab(key)}
            className={`rounded-lg px-3 py-1.5 text-sm font-medium ${tab === key ? 'bg-[var(--accent)] text-[var(--accent-fg)]' : 'bg-[var(--surface-muted)] text-[var(--text)]'}`}
          >
            {label}
          </button>
        ))}
      </div>

      {tab === 'packed' && (
        <DataTable caption="Packed retail finished goods" columns={fgCols} rows={packedRows} rowKey={(r) => `${r.skuId}-${r.warehouseId}`} isLoading={fgQuery.isLoading} emptyMessage="No packed finished goods on hand." />
      )}
      {tab === 'bulk' && (
        <DataTable caption="Bulk semi-finished stock" columns={fgCols} rows={bulkRows} rowKey={(r) => `${r.skuId}-${r.warehouseId}`} isLoading={fgQuery.isLoading} emptyMessage="No bulk semi-finished stock on hand." />
      )}
      {tab === 'batches' && (
        <DataTable caption="Packed FG batches" columns={batchCols} rows={packedBatchesQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={packedBatchesQuery.isLoading} emptyMessage="No packed FG batches yet." />
      )}
      {tab === 'expiring' && (
        <DataTable caption="Expiring finished goods watch" columns={batchCols} rows={expiringQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={expiringQuery.isLoading} emptyMessage="No batches expiring within 120 days." />
      )}

      <ModalDialog open={Boolean(traceBatchId)} onClose={() => setTraceBatchId(null)} title={`Batch Traceability — ${traceQuery.data?.batch.batchNumber ?? ''}`}>
        {traceQuery.isLoading && <p className="text-sm text-[var(--text-muted)]">Tracing lineage...</p>}
        {traceQuery.data && (
          <div className="space-y-3 text-sm">
            <div className="rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-3 text-xs">
              <strong>{traceQuery.data.batch.skuCode}</strong> · Remaining: {traceQuery.data.batch.remainingPackCount} packs ({traceQuery.data.batch.remainingQty} kg) · QC: {traceQuery.data.batch.qualityStatus}
            </div>
            <ol className="space-y-2">
              {traceQuery.data.lineage.map((step, idx) => (
                <li key={`${step.stage}-${idx}`} className="flex items-start gap-2.5 rounded-lg border border-[var(--border)] p-2.5 text-xs">
                  <Clock className="mt-0.5 h-4 w-4 shrink-0 text-[var(--accent)]" aria-hidden="true" />
                  <div className="space-y-0.5">
                    <div className="font-semibold">{step.stage} · <span className="font-mono">{step.documentNo}</span> ({step.eventDate})</div>
                    <div className="text-[var(--text-muted)]">{step.skuCode} ({step.quantity} kg) — {step.detail}</div>
                  </div>
                </li>
              ))}
            </ol>
          </div>
        )}
      </ModalDialog>
    </div>
  );
}
