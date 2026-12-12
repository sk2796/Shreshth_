import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { AlertTriangle, CheckCircle2, Lock, Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type {
  PackingOrderDto,
  PageResponse,
  ProductionOrderDto,
  SkuDto,
  WarehouseDto,
} from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function PackingPage() {
  const { hasAnyRole } = useAuth();
  const canPack = hasAnyRole('ADMIN', 'PACKAGING', 'PRODUCTION', 'STOREKEEPER');
  const qc = useQueryClient();
  const [createOpen, setCreateOpen] = useState(false);
  const [issueOrder, setIssueOrder] = useState<PackingOrderDto | null>(null);
  const [reconcileOrder, setReconcileOrder] = useState<PackingOrderDto | null>(null);
  const [pkgRecMap, setPkgRecMap] = useState<Record<string, { usedQty: string; returnedQty: string; damagedQty: string }>>({});
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const ordersQuery = useQuery({
    queryKey: ['packing-orders'],
    queryFn: () => apiFetch<PageResponse<PackingOrderDto>>('/packing/orders?size=50'),
  });
  const skusQuery = useQuery({ queryKey: ['skus-all'], queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100') });
  const whQuery = useQuery({ queryKey: ['wh-all'], queryFn: () => apiFetch<PageResponse<WarehouseDto>>('/masters/warehouses?size=50') });
  const prodQuery = useQuery({ queryKey: ['prod-orders'], queryFn: () => apiFetch<PageResponse<ProductionOrderDto>>('/production/orders?size=50') });

  const createForm = useForm({
    defaultValues: {
      packingDate: new Date().toISOString().slice(0, 10),
      productionOrderId: '',
      bulkSkuId: '',
      bulkWarehouseId: '',
      targetSkuId: '',
      targetWarehouseId: '',
      lineName: 'FFS-Pouch-Line-1',
      plannedBulkKg: '250.000',
      remarks: '',
    },
  });

  const issueForm = useForm({
    defaultValues: {
      issueDate: new Date().toISOString().slice(0, 10),
      bulkQtyKg: '250.000',
      packagingSkuId: '',
      packagingWarehouseId: '',
      packagingQty: '500.000',
    },
  });

  const recForm = useForm({
    defaultValues: {
      reconcileDate: new Date().toISOString().slice(0, 10),
      actualPackCount: '496',
      remainingBulkKg: '0.000',
      labourOverheadCost: '350.00',
      qualityStatus: 'PASSED',
      varianceReason: '',
    },
  });

  const watchPacks = Number(recForm.watch('actualPackCount') || 0);
  const watchRem = Number(recForm.watch('remainingBulkKg') || 0);
  const previewIssued = reconcileOrder ? Number(reconcileOrder.bulkIssuedKg || 0) : 0;
  const previewWeight = reconcileOrder ? Number(reconcileOrder.packWeightKg || 0) : 0;
  const previewPackedKg = watchPacks * previewWeight;
  const previewLoss = previewIssued - (previewPackedKg + watchRem);
  const previewLossPct = previewIssued > 0 ? (previewLoss / previewIssued) * 100 : 0;

  const createMut = useMutation({
    mutationFn: (v: any) => apiFetch('/packing/orders', {
      method: 'POST',
      body: JSON.stringify({ ...v, productionOrderId: v.productionOrderId || null }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['packing-orders'] }); setCreateOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to plan packing order'),
  });

  const issueMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/packing/orders/${issueOrder!.id}/issue`, {
      method: 'POST',
      body: JSON.stringify({
        issueDate: v.issueDate,
        bulkQtyKg: v.bulkQtyKg,
        packagingMaterials: v.packagingSkuId && Number(v.packagingQty) > 0
          ? [{ packagingSkuId: v.packagingSkuId, warehouseId: v.packagingWarehouseId, quantity: v.packagingQty }]
          : [],
      }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['packing-orders'] }); qc.invalidateQueries({ queryKey: ['fg-summary'] }); setIssueOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Issue failed'),
  });

  const recMut = useMutation({
    mutationFn: (v: any) => {
      const packagingReconciliation = (reconcileOrder?.materialIssues ?? []).map((m) => {
        const entry = pkgRecMap[m.id] ?? { usedQty: m.issuedQty, returnedQty: '0.000', damagedQty: '0.000' };
        return { issueLineId: m.id, ...entry };
      });
      return apiFetch(`/packing/orders/${reconcileOrder!.id}/reconcile`, {
        method: 'POST',
        body: JSON.stringify({
          reconcileDate: v.reconcileDate,
          actualPackCount: Number(v.actualPackCount),
          remainingBulkKg: v.remainingBulkKg,
          labourOverheadCost: v.labourOverheadCost,
          qualityStatus: v.qualityStatus,
          packagingReconciliation,
          varianceReason: v.varianceReason || null,
        }),
      });
    },
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['packing-orders'] }); qc.invalidateQueries({ queryKey: ['fg-summary'] }); setReconcileOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Reconciliation failed'),
  });

  const releaseMut = useMutation({
    mutationFn: (id: string) => apiFetch(`/packing/orders/${id}/release`, {
      method: 'POST',
      body: JSON.stringify({ qualityStatus: 'PASSED', comments: 'QC passed for retail dispatch' }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['packing-orders'] }); qc.invalidateQueries({ queryKey: ['fg-summary'] }); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'QC release failed'),
  });

  const openReconcile = (order: PackingOrderDto) => {
    setErrMsg(null);
    const map: Record<string, { usedQty: string; returnedQty: string; damagedQty: string }> = {};
    for (const m of order.materialIssues) {
      map[m.id] = { usedQty: m.issuedQty, returnedQty: '0.000', damagedQty: '0.000' };
    }
    setPkgRecMap(map);
    setReconcileOrder(order);
    recForm.reset({
      reconcileDate: new Date().toISOString().slice(0, 10),
      actualPackCount: String(order.expectedPackCount),
      remainingBulkKg: '0.000',
      labourOverheadCost: '300.00',
      qualityStatus: 'PASSED',
      varianceReason: '',
    });
  };

  const allSkus = skusQuery.data?.content ?? [];
  const bulkSkus = allSkus.filter((s) => s.itemType === 'SEMI_FINISHED' || s.packWeightKg === '1.000');
  const fgSkus = allSkus.filter((s) => s.itemType === 'FINISHED_GOOD');
  const pkgSkus = allSkus.filter((s) => s.itemType === 'PACKAGING_MATERIAL');
  const warehouses = whQuery.data?.content ?? [];
  const pkgWarehouses = warehouses.filter((w) => w.warehouseType === 'PACKAGING_STORE');

  const columns: ColumnDef<PackingOrderDto>[] = [
    { key: 'no', header: 'Packing No', render: (r) => <span className="font-mono text-xs font-medium">{r.packingNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.packingDate },
    { key: 'flow', header: 'Bulk → Retail Pack', render: (r) => `${r.bulkSkuCode} → ${r.targetSkuCode} (${r.packWeightKg} kg)` },
    { key: 'src', header: 'Source Milling', render: (r) => r.productionBatchNumber || r.sourceBatchNumber || 'FIFO Bulk' },
    { key: 'issued', header: 'Bulk Issued (kg)', align: 'right', render: (r) => r.bulkIssuedKg },
    { key: 'packs', header: 'Actual / Exp Packs', align: 'right', render: (r) => <span className="font-mono font-medium">{r.actualPackCount} / {r.expectedPackCount}</span> },
    {
      key: 'loss', header: 'Loss (kg / %)', align: 'right',
      render: (r) => (
        <span className={`inline-flex items-center gap-1 font-mono ${r.lossAlert ? 'text-amber-600 dark:text-amber-400' : ''}`}>
          {r.lossAlert && <AlertTriangle className="h-3.5 w-3.5" aria-label="Packing loss above 1.5%" />}
          {r.packingLossKg} ({r.lossPercent}%)
        </span>
      ),
    },
    { key: 'cost', header: 'Cost/Pack (₹)', align: 'right', render: (r) => r.costPerPack },
    {
      key: 'status', header: 'Status / QC',
      render: (r) => (
        <span className="inline-flex items-center gap-1 rounded bg-[var(--surface-muted)] px-2 py-0.5 text-xs font-medium">
          {r.status === 'RECONCILED' && <Lock className="h-3 w-3" aria-hidden="true" />}
          {r.status} · {r.qualityStatus}
        </span>
      ),
    },
    ...(canPack
      ? [{
          key: 'act', header: 'Actions', align: 'right' as const,
          render: (r: PackingOrderDto) => (
            <div className="flex justify-end gap-1.5">
              {r.status !== 'RECONCILED' && (
                <button
                  type="button"
                  onClick={() => {
                    setErrMsg(null);
                    setIssueOrder(r);
                    issueForm.reset({
                      issueDate: new Date().toISOString().slice(0, 10),
                      bulkQtyKg: r.plannedBulkKg,
                      packagingSkuId: pkgSkus[0]?.id ?? '',
                      packagingWarehouseId: pkgWarehouses[0]?.id ?? '',
                      packagingQty: String(Math.floor(Number(r.plannedBulkKg) / Number(r.packWeightKg || 1))),
                    });
                  }}
                  className="rounded border border-[var(--border)] px-2 py-1 text-xs"
                >
                  Issue Bulk &amp; Pouches
                </button>
              )}
              {r.status === 'ISSUED' && (
                <button
                  type="button"
                  onClick={() => openReconcile(r)}
                  className="rounded bg-[var(--accent)] px-2 py-1 text-xs font-medium text-[var(--accent-fg)]"
                >
                  Reconcile Packs
                </button>
              )}
              {r.status === 'RECONCILED' && r.qualityStatus === 'HOLD' && (
                <button
                  type="button"
                  onClick={() => releaseMut.mutate(r.id)}
                  className="inline-flex items-center gap-1 rounded border border-emerald-500/40 px-2 py-1 text-xs text-emerald-700 dark:text-emerald-300"
                >
                  <CheckCircle2 className="h-3 w-3" /> Release QC
                </button>
              )}
            </div>
          ),
        }]
      : []),
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-lg font-semibold">In-House Packing &amp; Reconciliation</h1>
          <p className="text-xs text-[var(--text-muted)]">
            Convert bulk flour/besan/sooji batches into retail packs (100 g – 10 kg) with full pouch and mass reconciliation.
          </p>
        </div>
        {canPack && (
          <button
            type="button"
            onClick={() => {
              setErrMsg(null);
              createForm.reset({
                packingDate: new Date().toISOString().slice(0, 10),
                productionOrderId: prodQuery.data?.content[0]?.id ?? '',
                bulkSkuId: bulkSkus[0]?.id ?? '',
                bulkWarehouseId: warehouses.find((w) => w.warehouseType === 'BULK_FLOUR')?.id ?? '',
                targetSkuId: fgSkus[0]?.id ?? '',
                targetWarehouseId: warehouses.find((w) => w.warehouseType === 'FINISHED_GOODS')?.id ?? '',
                lineName: 'FFS-Pouch-Line-1',
                plannedBulkKg: '250.000',
                remarks: '',
              });
              setCreateOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--accent)] px-3 py-1.5 text-sm font-medium text-[var(--accent-fg)]"
          >
            <Plus className="h-4 w-4" aria-hidden="true" /> Plan Packing Order
          </button>
        )}
      </div>

      {errMsg && <p className="rounded-lg bg-[var(--danger)]/10 px-3 py-2 text-sm text-[var(--danger)]">{errMsg}</p>}

      <DataTable
        caption="In-house packing orders"
        columns={columns}
        rows={ordersQuery.data?.content ?? []}
        rowKey={(r) => r.id}
        isLoading={ordersQuery.isLoading}
        emptyMessage="No in-house packing orders yet."
      />

      <ModalDialog open={createOpen} onClose={() => setCreateOpen(false)} title="Plan In-House Packing Order">
        <form onSubmit={createForm.handleSubmit((v) => createMut.mutate(v))} className="space-y-3">
          {errMsg && <p className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</p>}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Packing Date" required>{(id) => <TextInput id={id} type="date" {...createForm.register('packingDate')} />}</FormField>
            <FormField label="Packing Line">{(id) => <TextInput id={id} {...createForm.register('lineName')} />}</FormField>
            <FormField label="Source Milling Batch (Traceability)">{(id) => (
              <SelectInput id={id} {...createForm.register('productionOrderId')}>
                <option value="">FIFO from Bulk Warehouse</option>
                {(prodQuery.data?.content ?? []).filter((p) => p.status === 'CLOSED').map((p) => (
                  <option key={p.id} value={p.id}>{p.batchNumber} ({p.outputSkuCode})</option>
                ))}
              </SelectInput>
            )}</FormField>
            <FormField label="Planned Bulk (kg)" required>{(id) => <TextInput id={id} {...createForm.register('plannedBulkKg')} />}</FormField>
            <FormField label="Bulk SKU" required>{(id) => (
              <SelectInput id={id} {...createForm.register('bulkSkuId')}>
                {allSkus.map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Bulk Source Warehouse" required>{(id) => (
              <SelectInput id={id} {...createForm.register('bulkWarehouseId')}>
                {warehouses.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Target Retail Pack SKU" required>{(id) => (
              <SelectInput id={id} {...createForm.register('targetSkuId')}>
                {fgSkus.map((s) => <option key={s.id} value={s.id}>{s.code} ({s.packWeightKg} kg) — {s.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Target FG Warehouse" required>{(id) => (
              <SelectInput id={id} {...createForm.register('targetWarehouseId')}>
                {warehouses.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </SelectInput>
            )}</FormField>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="rounded-lg border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button>
            <button type="submit" disabled={createMut.isPending} className="rounded-lg bg-[var(--accent)] px-4 py-1.5 text-sm font-medium text-[var(--accent-fg)]">Create Order</button>
          </div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(issueOrder)} onClose={() => setIssueOrder(null)} title={`Issue Materials — ${issueOrder?.packingNo ?? ''}`}>
        <form onSubmit={issueForm.handleSubmit((v) => issueMut.mutate(v))} className="space-y-3">
          {errMsg && <p className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</p>}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Issue Date" required>{(id) => <TextInput id={id} type="date" {...issueForm.register('issueDate')} />}</FormField>
            <FormField label="Bulk Qty (kg, FIFO)" required>{(id) => <TextInput id={id} {...issueForm.register('bulkQtyKg')} />}</FormField>
            <FormField label="Packaging SKU (Pouches / Bags)">{(id) => (
              <SelectInput id={id} {...issueForm.register('packagingSkuId')}>
                <option value="">None</option>
                {pkgSkus.map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Packaging Store Warehouse">{(id) => (
              <SelectInput id={id} {...issueForm.register('packagingWarehouseId')}>
                <option value="">Select store</option>
                {warehouses.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Pouches / Units Issued">{(id) => <TextInput id={id} {...issueForm.register('packagingQty')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setIssueOrder(null)} className="rounded-lg border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button>
            <button type="submit" disabled={issueMut.isPending} className="rounded-lg bg-[var(--accent)] px-4 py-1.5 text-sm font-medium text-[var(--accent-fg)]">Issue FIFO</button>
          </div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(reconcileOrder)} onClose={() => setReconcileOrder(null)} title={`Reconcile Packing — ${reconcileOrder?.packingNo ?? ''}`}>
        <form onSubmit={recForm.handleSubmit((v) => recMut.mutate(v))} className="space-y-3">
          {errMsg && <p className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</p>}
          <div className="rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-3 text-xs space-y-1">
            <p>Bulk Issued: <strong className="font-mono">{reconcileOrder?.bulkIssuedKg} kg</strong> · Expected Packs: <strong className="font-mono">{reconcileOrder?.expectedPackCount}</strong></p>
            <p>
              Packed Weight: <strong className="font-mono">{previewPackedKg.toFixed(3)} kg</strong> ·
              System Packing Loss:{' '}
              <strong className={`font-mono ${previewLoss < 0 ? 'text-[var(--danger)]' : previewLossPct > 1.5 ? 'text-amber-600 dark:text-amber-400' : ''}`}>
                {previewLoss.toFixed(3)} kg ({previewLossPct.toFixed(2)}%)
              </strong>
            </p>
          </div>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Reconcile Date" required>{(id) => <TextInput id={id} type="date" {...recForm.register('reconcileDate')} />}</FormField>
            <FormField label="Actual Good Packs" required>{(id) => <TextInput id={id} type="number" {...recForm.register('actualPackCount')} />}</FormField>
            <FormField label="Remaining Bulk Returned (kg)">{(id) => <TextInput id={id} {...recForm.register('remainingBulkKg')} />}</FormField>
            <FormField label="Packing Labour & Overhead (₹)">{(id) => <TextInput id={id} {...recForm.register('labourOverheadCost')} />}</FormField>
            <FormField label="Quality Release Status" required>{(id) => (
              <SelectInput id={id} {...recForm.register('qualityStatus')}>
                <option value="PASSED">PASSED (Release FG for Sale)</option>
                <option value="HOLD">HOLD (Hold Pending QC)</option>
                <option value="REJECTED">REJECTED (Block Batch)</option>
              </SelectInput>
            )}</FormField>
            <FormField label="Variance / Loss Notes">{(id) => <TextInput id={id} {...recForm.register('varianceReason')} />}</FormField>
          </div>

          {(reconcileOrder?.materialIssues.length ?? 0) > 0 && (
            <div className="space-y-2 rounded-lg border border-[var(--border)] p-3">
              <p className="text-xs font-semibold">Packaging Material Accountability (Used + Returned + Damaged = Issued)</p>
              {reconcileOrder!.materialIssues.map((m) => {
                const val = pkgRecMap[m.id] ?? { usedQty: m.issuedQty, returnedQty: '0.000', damagedQty: '0.000' };
                const updateLine = (field: 'usedQty' | 'returnedQty' | 'damagedQty', next: string) =>
                  setPkgRecMap((prev) => ({ ...prev, [m.id]: { ...val, [field]: next } }));
                return (
                  <div key={m.id} className="grid grid-cols-4 items-center gap-2 text-xs">
                    <span className="font-mono">{m.packagingSkuCode} ({m.issuedQty})</span>
                    <TextInput aria-label="Used qty" value={val.usedQty} onChange={(e) => updateLine('usedQty', e.target.value)} placeholder="Used" />
                    <TextInput aria-label="Returned qty" value={val.returnedQty} onChange={(e) => updateLine('returnedQty', e.target.value)} placeholder="Returned" />
                    <TextInput aria-label="Damaged qty" value={val.damagedQty} onChange={(e) => updateLine('damagedQty', e.target.value)} placeholder="Damaged" />
                  </div>
                );
              })}
            </div>
          )}

          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setReconcileOrder(null)} className="rounded-lg border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button>
            <button type="submit" disabled={recMut.isPending || previewLoss < 0} className="rounded-lg bg-[var(--accent)] px-4 py-1.5 text-sm font-medium text-[var(--accent-fg)]">Reconcile &amp; Post FG</button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
