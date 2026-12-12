import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { ArrowRightLeft, Sliders } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type {
  PageResponse,
  StockAdjustmentDto,
  StockBatchDto,
  StockSummaryRow,
  StockTransactionDto,
  WarehouseDto,
} from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function InventoryPage() {
  const { hasAnyRole } = useAuth();
  const canMove = hasAnyRole('ADMIN', 'STOREKEEPER', 'PRODUCTION', 'PACKAGING');
  const isAdmin = hasAnyRole('ADMIN');
  const qc = useQueryClient();
  const [tab, setTab] = useState<'summary' | 'batches' | 'ledger' | 'adjustments'>('summary');
  const [trfOpen, setTrfOpen] = useState(false);
  const [adjOpen, setAdjOpen] = useState(false);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const summaryQuery = useQuery({ queryKey: ['inv-summary'], queryFn: () => apiFetch<StockSummaryRow[]>('/inventory/summary') });
  const batchesQuery = useQuery({ queryKey: ['inv-batches'], queryFn: () => apiFetch<PageResponse<StockBatchDto>>('/inventory/batches?size=50') });
  const ledgerQuery = useQuery({ queryKey: ['inv-ledger'], queryFn: () => apiFetch<PageResponse<StockTransactionDto>>('/inventory/ledger?size=50') });
  const adjQuery = useQuery({ queryKey: ['inv-adj'], queryFn: () => apiFetch<PageResponse<StockAdjustmentDto>>('/inventory/adjustments?size=50') });
  const whQuery = useQuery({ queryKey: ['warehouses-all'], queryFn: () => apiFetch<PageResponse<WarehouseDto>>('/masters/warehouses?size=50') });

  const trfForm = useForm({ defaultValues: { transferDate: new Date().toISOString().slice(0, 10), sourceBatchId: '', toWarehouseId: '', quantity: '100.000', remarks: '' } });
  const adjForm = useForm({ defaultValues: { adjustmentDate: new Date().toISOString().slice(0, 10), batchId: '', quantityDelta: '-5.000', reason: '' } });

  const transferMut = useMutation({
    mutationFn: (v: any) => apiFetch('/inventory/transfers', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['inv-summary'] });
      qc.invalidateQueries({ queryKey: ['inv-batches'] });
      qc.invalidateQueries({ queryKey: ['inv-ledger'] });
      setTrfOpen(false);
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Transfer failed'),
  });

  const adjMut = useMutation({
    mutationFn: (v: any) => apiFetch('/inventory/adjustments', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['inv-adj'] }); setAdjOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Adjustment request failed'),
  });

  const approveAdj = useMutation({
    mutationFn: (id: string) => apiFetch(`/inventory/adjustments/${id}/approve`, { method: 'POST', body: JSON.stringify({ comments: 'Approved' }) }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['inv-adj'] });
      qc.invalidateQueries({ queryKey: ['inv-summary'] });
      qc.invalidateQueries({ queryKey: ['inv-batches'] });
      qc.invalidateQueries({ queryKey: ['inv-ledger'] });
    },
  });

  const summaryCols: ColumnDef<StockSummaryRow>[] = [
    { key: 'sku', header: 'SKU', render: (r) => <span className="font-mono text-xs font-medium">{r.skuCode}</span> },
    { key: 'name', header: 'Material / Product', render: (r) => r.skuName },
    { key: 'type', header: 'Class', render: (r) => r.itemType },
    { key: 'wh', header: 'Warehouse', render: (r) => `${r.warehouseCode} (${r.warehouseType})` },
    { key: 'qty', header: 'On Hand (kg)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.onHandQty}</span> },
    { key: 'val', header: 'Value (₹)', align: 'right', render: (r) => r.stockValue },
    { key: 'alert', header: 'Status', render: (r) => r.belowReorder ? <span className="rounded bg-amber-500/20 px-2 py-0.5 text-xs font-medium text-amber-700 dark:text-amber-300">Low Stock</span> : 'OK' },
  ];

  const batchCols: ColumnDef<StockBatchDto>[] = [
    { key: 'batch', header: 'Batch / Lot', render: (r) => <span className="font-mono text-xs font-medium">{r.batchNumber}</span> },
    { key: 'sku', header: 'SKU', render: (r) => r.skuCode },
    { key: 'wh', header: 'Warehouse', render: (r) => r.warehouseCode },
    { key: 'rec', header: 'Received', render: (r) => r.receivedDate },
    { key: 'rem', header: 'Remaining / Init', align: 'right', render: (r) => `${r.remainingQty} / ${r.initialQty}` },
    { key: 'cost', header: 'Cost/kg (₹)', align: 'right', render: (r) => r.unitCost },
    { key: 'qc', header: 'QC / Status', render: (r) => `${r.qualityStatus} / ${r.status}` },
  ];

  const ledgerCols: ColumnDef<StockTransactionDto>[] = [
    { key: 'txNo', header: 'Tx No', render: (r) => <span className="font-mono text-xs">{r.txNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.txDate },
    { key: 'type', header: 'Type', render: (r) => r.txType },
    { key: 'sku', header: 'SKU / Batch', render: (r) => `${r.skuCode} (${r.batchNumber})` },
    { key: 'wh', header: 'Warehouse', render: (r) => r.warehouseCode },
    { key: 'in', header: 'Inward', align: 'right', render: (r) => r.inwardQty },
    { key: 'out', header: 'Outward', align: 'right', render: (r) => r.outwardQty },
    { key: 'bal', header: 'Balance', align: 'right', render: (r) => <span className="font-mono font-medium">{r.balanceAfter}</span> },
  ];

  const adjCols: ColumnDef<StockAdjustmentDto>[] = [
    { key: 'no', header: 'Adj No', render: (r) => <span className="font-mono text-xs font-medium">{r.adjustmentNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.adjustmentDate },
    { key: 'batch', header: 'SKU / Batch', render: (r) => `${r.skuCode} (${r.batchNumber})` },
    { key: 'delta', header: 'Delta (kg)', align: 'right', render: (r) => r.quantityDelta },
    { key: 'reason', header: 'Reason', render: (r) => r.reason },
    { key: 'status', header: 'Approval', render: (r) => r.status },
    {
      key: 'act', header: 'Action', align: 'right',
      render: (r) => r.status === 'PENDING' && isAdmin ? (
        <button type="button" onClick={() => approveAdj.mutate(r.id)} className="rounded bg-[var(--accent)] px-2.5 py-1 text-xs font-medium text-[var(--accent-fg)]">
          Approve
        </button>
      ) : <span className="text-xs text-[var(--text-muted)]">{r.approvedBy ?? '—'}</span>,
    },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Inventory &amp; Stock Ledger</h1>
          <p className="text-xs text-[var(--text-muted)]">Batch-wise FIFO/FEFO stock, virtual job-worker transfers, and append-only ledger</p>
        </div>
        {canMove && (
          <div className="flex gap-2">
            <button type="button" onClick={() => {
              setErrMsg(null);
              trfForm.reset({
                transferDate: new Date().toISOString().slice(0, 10),
                sourceBatchId: batchesQuery.data?.content[0]?.id ?? '',
                toWarehouseId: whQuery.data?.content[1]?.id ?? whQuery.data?.content[0]?.id ?? '',
                quantity: '100.000', remarks: '',
              });
              setTrfOpen(true);
            }} className="inline-flex items-center gap-1 rounded-md border border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-xs font-medium">
              <ArrowRightLeft className="h-3.5 w-3.5" aria-hidden="true" /> Transfer Stock
            </button>
            <button type="button" onClick={() => {
              setErrMsg(null);
              adjForm.reset({
                adjustmentDate: new Date().toISOString().slice(0, 10),
                batchId: batchesQuery.data?.content[0]?.id ?? '',
                quantityDelta: '-5.000', reason: '',
              });
              setAdjOpen(true);
            }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
              <Sliders className="h-3.5 w-3.5" aria-hidden="true" /> Request Adjustment
            </button>
          </div>
        )}
      </div>

      <div role="tablist" className="inline-flex flex-wrap rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-0.5 text-xs">
        {([
          ['summary', `Stock On Hand (${summaryQuery.data?.length ?? 0})`],
          ['batches', `Batches / Lots (${batchesQuery.data?.totalElements ?? 0})`],
          ['ledger', `Stock Ledger (${ledgerQuery.data?.totalElements ?? 0})`],
          ['adjustments', `Adjustments (${adjQuery.data?.totalElements ?? 0})`],
        ] as const).map(([key, label]) => (
          <button key={key} role="tab" type="button" aria-selected={tab === key} onClick={() => setTab(key)} className={`rounded-md px-3 py-1.5 font-medium ${tab === key ? 'bg-[var(--surface)] text-[var(--text)]' : 'text-[var(--text-muted)]'}`}>
            {label}
          </button>
        ))}
      </div>

      {tab === 'summary' && <DataTable caption="Stock on hand summary" rows={summaryQuery.data ?? []} columns={summaryCols} rowKey={(r) => `${r.skuId}-${r.warehouseId}`} isLoading={summaryQuery.isLoading} />}
      {tab === 'batches' && <DataTable caption="Stock batches" rows={batchesQuery.data?.content ?? []} columns={batchCols} rowKey={(r) => r.id} isLoading={batchesQuery.isLoading} />}
      {tab === 'ledger' && <DataTable caption="Append-only stock ledger" rows={ledgerQuery.data?.content ?? []} columns={ledgerCols} rowKey={(r) => r.id} isLoading={ledgerQuery.isLoading} />}
      {tab === 'adjustments' && <DataTable caption="Stock adjustments" rows={adjQuery.data?.content ?? []} columns={adjCols} rowKey={(r) => r.id} isLoading={adjQuery.isLoading} />}

      <ModalDialog open={trfOpen} onClose={() => setTrfOpen(false)} title="Warehouse / Job-Worker Stock Transfer">
        <form onSubmit={trfForm.handleSubmit((v) => transferMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <FormField label="Date" required>{(id) => <TextInput id={id} type="date" {...trfForm.register('transferDate')} />}</FormField>
          <FormField label="Source Batch" required>{(id) => <SelectInput id={id} {...trfForm.register('sourceBatchId')}>{(batchesQuery.data?.content ?? []).filter((b) => Number(b.remainingQty) > 0).map((b) => <option key={b.id} value={b.id}>{b.batchNumber} ({b.skuCode} @ {b.warehouseCode}: {b.remainingQty} kg)</option>)}</SelectInput>}</FormField>
          <FormField label="Destination Warehouse" required>{(id) => <SelectInput id={id} {...trfForm.register('toWarehouseId')}>{(whQuery.data?.content ?? []).map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name} ({w.warehouseType})</option>)}</SelectInput>}</FormField>
          <FormField label="Quantity (kg)" required>{(id) => <TextInput id={id} {...trfForm.register('quantity')} />}</FormField>
          <FormField label="Remarks">{(id) => <TextInput id={id} {...trfForm.register('remarks')} />}</FormField>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setTrfOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Transfer</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={adjOpen} onClose={() => setAdjOpen(false)} title="Request Stock Adjustment (Requires Approval)">
        <form onSubmit={adjForm.handleSubmit((v) => adjMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <FormField label="Date" required>{(id) => <TextInput id={id} type="date" {...adjForm.register('adjustmentDate')} />}</FormField>
          <FormField label="Batch" required>{(id) => <SelectInput id={id} {...adjForm.register('batchId')}>{(batchesQuery.data?.content ?? []).map((b) => <option key={b.id} value={b.id}>{b.batchNumber} ({b.skuCode}: {b.remainingQty} kg)</option>)}</SelectInput>}</FormField>
          <FormField label="Quantity Delta (+ or - kg)" required>{(id) => <TextInput id={id} {...adjForm.register('quantityDelta')} />}</FormField>
          <FormField label="Reason" required>{(id) => <TextInput id={id} {...adjForm.register('reason')} />}</FormField>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setAdjOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Submit Request</button></div>
        </form>
      </ModalDialog>
    </div>
  );
}
