import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { AlertTriangle, Lock, Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { PageResponse, ProductionOrderDto, SkuDto, WarehouseDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function ProductionPage() {
  const { hasAnyRole } = useAuth();
  const canProduce = hasAnyRole('ADMIN', 'PRODUCTION');
  const qc = useQueryClient();
  const [createOpen, setCreateOpen] = useState(false);
  const [issueOrder, setIssueOrder] = useState<ProductionOrderDto | null>(null);
  const [closeOrder, setCloseOrder] = useState<ProductionOrderDto | null>(null);
  const [adjOrder, setAdjOrder] = useState<ProductionOrderDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const ordersQuery = useQuery({
    queryKey: ['prod-orders'],
    queryFn: () => apiFetch<PageResponse<ProductionOrderDto>>('/production/orders?size=50'),
  });
  const skusQuery = useQuery({ queryKey: ['skus-all'], queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100') });
  const whQuery = useQuery({ queryKey: ['wh-all'], queryFn: () => apiFetch<PageResponse<WarehouseDto>>('/masters/warehouses?size=50') });

  const createForm = useForm({
    defaultValues: {
      batchNumber: '', productionDate: new Date().toISOString().slice(0, 10),
      inputSkuId: '', outputSkuId: '', byproductSkuId: '',
      sourceWarehouseId: '', outputWarehouseId: '', byproductWarehouseId: '',
      machineLine: 'Chakki-Line-1', supervisorName: '', plannedInputKg: '500.000', remarks: '',
    },
  });
  const issueForm = useForm({ defaultValues: { issueDate: new Date().toISOString().slice(0, 10), inputQtyKg: '500.000', remarks: '' } });
  const closeForm = useForm({
    defaultValues: { flourOutputKg: '485.000', byproductKg: '10.000', directLabourCost: '600.00', overheadCost: '400.00', remarks: '' },
  });
  const adjForm = useForm({ defaultValues: { adjustmentDate: new Date().toISOString().slice(0, 10), flourDeltaKg: '1.000', byproductDeltaKg: '0.000', reason: '' } });

  const watchFlour = closeForm.watch('flourOutputKg');
  const watchBp = closeForm.watch('byproductKg');
  const previewInput = closeOrder ? Number(closeOrder.actualInputKg || 0) : 0;
  const previewFlour = Number(watchFlour || 0);
  const previewBp = Number(watchBp || 0);
  const previewWastage = previewInput - (previewFlour + previewBp);
  const previewYield = previewInput > 0 ? (previewFlour / previewInput) * 100 : 0;

  const createMut = useMutation({
    mutationFn: (v: any) => apiFetch('/production/orders', {
      method: 'POST',
      body: JSON.stringify({ ...v, byproductSkuId: v.byproductSkuId || null, byproductWarehouseId: v.byproductWarehouseId || null }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['prod-orders'] }); setCreateOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Create failed'),
  });

  const issueMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/production/orders/${issueOrder!.id}/issue`, { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['prod-orders'] }); setIssueOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Issue failed'),
  });

  const closeMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/production/orders/${closeOrder!.id}/close`, { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['prod-orders'] }); setCloseOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Close failed'),
  });

  const adjMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/production/orders/${adjOrder!.id}/adjustments`, { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['prod-orders'] }); setAdjOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Adjustment failed'),
  });

  const columns: ColumnDef<ProductionOrderDto>[] = [
    { key: 'batch', header: 'Batch No', render: (r) => <span className="font-mono text-xs font-medium">{r.batchNumber}</span> },
    { key: 'date', header: 'Date', render: (r) => r.productionDate },
    { key: 'flow', header: 'Input → Output', render: (r) => `${r.inputSkuCode} → ${r.outputSkuCode}` },
    { key: 'in', header: 'Input (kg)', align: 'right', render: (r) => r.actualInputKg },
    { key: 'out', header: 'Flour / Byprod (kg)', align: 'right', render: (r) => `${r.effectiveFlourKg} / ${r.effectiveByproductKg}` },
    { key: 'waste', header: 'Wastage (kg)', align: 'right', render: (r) => <span className="font-mono">{r.effectiveWastageKg}</span> },
    {
      key: 'yield', header: 'Yield %', align: 'right',
      render: (r) => (
        <span className={`inline-flex items-center gap-1 font-mono font-medium ${r.yieldAlert ? 'text-amber-600 dark:text-amber-400' : ''}`}>
          {r.yieldAlert && <AlertTriangle className="h-3.5 w-3.5" aria-label="Outside expected yield range" />}
          {r.effectiveYieldPercent}%
        </span>
      ),
    },
    { key: 'cost', header: 'Unit Cost (₹/kg)', align: 'right', render: (r) => r.outputUnitCost },
    {
      key: 'status', header: 'Status',
      render: (r) => (
        <span className="inline-flex items-center gap-1 rounded bg-[var(--surface-muted)] px-2 py-0.5 text-xs font-medium">
          {r.status === 'CLOSED' && <Lock className="h-3 w-3" aria-hidden="true" />}
          {r.status}
        </span>
      ),
    },
    ...(canProduce
      ? [{
          key: 'act', header: 'Action', align: 'right' as const,
          render: (r: ProductionOrderDto) => (
            <div className="flex justify-end gap-1.5">
              {r.status === 'PLANNED' && (
                <button type="button" onClick={() => { setErrMsg(null); setIssueOrder(r); issueForm.reset({ issueDate: r.productionDate, inputQtyKg: r.plannedInputKg, remarks: '' }); }} className="rounded border border-[var(--border)] px-2 py-1 text-xs">
                  Issue FIFO
                </button>
              )}
              {r.status === 'ISSUED' && (
                <button type="button" onClick={() => { setErrMsg(null); setCloseOrder(r); closeForm.reset({ flourOutputKg: r.actualInputKg, byproductKg: '0.000', directLabourCost: '0.00', overheadCost: '0.00', remarks: '' }); }} className="rounded bg-[var(--accent)] px-2 py-1 text-xs font-medium text-[var(--accent-fg)]">
                  Close Batch
                </button>
              )}
              {r.status === 'CLOSED' && (
                <button type="button" onClick={() => { setErrMsg(null); setAdjOrder(r); adjForm.reset({ adjustmentDate: new Date().toISOString().slice(0, 10), flourDeltaKg: '0.000', byproductDeltaKg: '0.000', reason: '' }); }} className="rounded border border-[var(--border)] px-2 py-1 text-xs">
                  Adjust
                </button>
              )}
            </div>
          ),
        }]
      : []),
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Production &amp; Milling Batches (In-House)</h1>
          <p className="text-xs text-[var(--text-muted)]">System-enforced mass balance (Input = Flour + Bran + Computed Wastage) &amp; WIP costing</p>
        </div>
        {canProduce && (
          <button type="button" onClick={() => {
            setErrMsg(null);
            const skus = skusQuery.data?.content ?? [];
            const whs = whQuery.data?.content ?? [];
            createForm.reset({
              batchNumber: '', productionDate: new Date().toISOString().slice(0, 10),
              inputSkuId: skus[0]?.id ?? '', outputSkuId: skus[1]?.id ?? skus[0]?.id ?? '', byproductSkuId: '',
              sourceWarehouseId: whs[0]?.id ?? '', outputWarehouseId: whs[1]?.id ?? whs[0]?.id ?? '', byproductWarehouseId: '',
              machineLine: 'Chakki-Line-1', supervisorName: '', plannedInputKg: '500.000', remarks: '',
            });
            setCreateOpen(true);
          }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
            <Plus className="h-4 w-4" aria-hidden="true" /> Plan Batch
          </button>
        )}
      </div>

      <DataTable caption="Production orders" rows={ordersQuery.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={ordersQuery.isLoading} />

      <ModalDialog open={createOpen} onClose={() => setCreateOpen(false)} title="Plan Milling / Production Batch">
        <form onSubmit={createForm.handleSubmit((v) => createMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Production Date" required>{(id) => <TextInput id={id} type="date" {...createForm.register('productionDate')} />}</FormField>
            <FormField label="Batch Number (auto if blank)">{(id) => <TextInput id={id} {...createForm.register('batchNumber')} />}</FormField>
            <FormField label="Raw Input SKU" required>{(id) => <SelectInput id={id} {...createForm.register('inputSkuId')}>{(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Output Bulk SKU" required>{(id) => <SelectInput id={id} {...createForm.register('outputSkuId')}>{(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Source Warehouse" required>{(id) => <SelectInput id={id} {...createForm.register('sourceWarehouseId')}>{(whQuery.data?.content ?? []).map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Output Warehouse" required>{(id) => <SelectInput id={id} {...createForm.register('outputWarehouseId')}>{(whQuery.data?.content ?? []).map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}</SelectInput>}</FormField>
            <FormField label="By-Product SKU (optional)">{(id) => <SelectInput id={id} {...createForm.register('byproductSkuId')}><option value="">None</option>{(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Planned Input (kg)" required>{(id) => <TextInput id={id} {...createForm.register('plannedInputKg')} />}</FormField>
            <FormField label="Machine / Line">{(id) => <TextInput id={id} {...createForm.register('machineLine')} />}</FormField>
            <FormField label="Supervisor">{(id) => <TextInput id={id} {...createForm.register('supervisorName')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setCreateOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Create Batch</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(issueOrder)} onClose={() => setIssueOrder(null)} title={`Issue Raw Material (FIFO) — ${issueOrder?.batchNumber}`}>
        <form onSubmit={issueForm.handleSubmit((v) => issueMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <FormField label="Issue Date" required>{(id) => <TextInput id={id} type="date" {...issueForm.register('issueDate')} />}</FormField>
          <FormField label="Quantity to Issue (kg)" required>{(id) => <TextInput id={id} {...issueForm.register('inputQtyKg')} />}</FormField>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setIssueOrder(null)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Issue FIFO</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(closeOrder)} onClose={() => setCloseOrder(null)} title={`Close Batch — ${closeOrder?.batchNumber}`}>
        <form onSubmit={closeForm.handleSubmit((v) => closeMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-3 text-xs space-y-1">
            <div>Actual Input: <strong>{closeOrder?.actualInputKg} kg</strong></div>
            <div>System-Computed Wastage: <strong className={previewWastage < 0 ? 'text-[var(--danger)]' : ''}>{previewWastage.toFixed(3)} kg</strong> | Yield: <strong>{previewYield.toFixed(3)}%</strong></div>
          </div>
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Flour / Bulk Output (kg)" required>{(id) => <TextInput id={id} {...closeForm.register('flourOutputKg')} />}</FormField>
            <FormField label="Bran / By-Product (kg)" required>{(id) => <TextInput id={id} {...closeForm.register('byproductKg')} />}</FormField>
            <FormField label="Direct Labour Cost (₹)" required>{(id) => <TextInput id={id} {...closeForm.register('directLabourCost')} />}</FormField>
            <FormField label="Allocated Overhead (₹)" required>{(id) => <TextInput id={id} {...closeForm.register('overheadCost')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setCloseOrder(null)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Close &amp; Lock Batch</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(adjOrder)} onClose={() => setAdjOrder(null)} title={`Post Adjustment — ${adjOrder?.batchNumber}`}>
        <form onSubmit={adjForm.handleSubmit((v) => adjMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <FormField label="Date" required>{(id) => <TextInput id={id} type="date" {...adjForm.register('adjustmentDate')} />}</FormField>
          <FormField label="Flour Delta (kg)" required>{(id) => <TextInput id={id} {...adjForm.register('flourDeltaKg')} />}</FormField>
          <FormField label="By-Product Delta (kg)" required>{(id) => <TextInput id={id} {...adjForm.register('byproductDeltaKg')} />}</FormField>
          <FormField label="Reason" required>{(id) => <TextInput id={id} {...adjForm.register('reason')} />}</FormField>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setAdjOrder(null)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Post Adjustment</button></div>
        </form>
      </ModalDialog>
    </div>
  );
}
