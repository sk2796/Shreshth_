import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { FarmerDto, JobWorkOrderDto, PageResponse, SkuDto, WarehouseDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function JobWorkPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'PRODUCTION', 'PURCHASE', 'STOREKEEPER');
  const qc = useQueryClient();
  const [createOpen, setCreateOpen] = useState(false);
  const [issueOrder, setIssueOrder] = useState<JobWorkOrderDto | null>(null);
  const [receiveOrder, setReceiveOrder] = useState<JobWorkOrderDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const ordersQuery = useQuery({ queryKey: ['jw-orders'], queryFn: () => apiFetch<PageResponse<JobWorkOrderDto>>('/jobwork/orders?size=50') });
  const vendorsQuery = useQuery({ queryKey: ['farmers-all'], queryFn: () => apiFetch<PageResponse<FarmerDto>>('/masters/farmers?size=100') });
  const whQuery = useQuery({ queryKey: ['wh-all'], queryFn: () => apiFetch<PageResponse<WarehouseDto>>('/masters/warehouses?size=50') });
  const skusQuery = useQuery({ queryKey: ['skus-all'], queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100') });

  const createForm = useForm({
    defaultValues: {
      orderDate: new Date().toISOString().slice(0, 10), jobWorkerId: '', virtualWarehouseId: '',
      inputSkuId: '', outputSkuId: '', plannedSendKg: '500.000', jobWorkRatePerKg: '4.50', remarks: '',
    },
  });
  const issueForm = useForm({ defaultValues: { issueDate: new Date().toISOString().slice(0, 10), fromWarehouseId: '', quantityKg: '500.000' } });
  const recvForm = useForm({
    defaultValues: {
      receiptDate: new Date().toISOString().slice(0, 10), toWarehouseId: '',
      outputQty: '485.000', returnedScrapQty: '5.000', rejectedQty: '0.000',
      reconcileFinal: true, qualityStatus: 'PASSED', remarks: '',
    },
  });

  const createMut = useMutation({
    mutationFn: (v: any) => apiFetch('/jobwork/orders', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['jw-orders'] }); setCreateOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to create order'),
  });

  const issueMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/jobwork/orders/${issueOrder!.id}/issue`, { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['jw-orders'] }); setIssueOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Issue failed'),
  });

  const recvMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/jobwork/orders/${receiveOrder!.id}/receive`, { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['jw-orders'] }); setReceiveOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Receipt failed'),
  });

  const columns: ColumnDef<JobWorkOrderDto>[] = [
    { key: 'no', header: 'Order No', render: (r) => <span className="font-mono text-xs font-medium">{r.orderNo}</span> },
    { key: 'jw', header: 'Job Worker', render: (r) => r.jobWorkerName },
    { key: 'flow', header: 'Material Flow', render: (r) => `${r.inputSkuCode} → ${r.outputSkuCode}` },
    { key: 'sent', header: 'Sent (kg)', align: 'right', render: (r) => r.sentKg },
    { key: 'rec', header: 'Out / Scrap / Loss', align: 'right', render: (r) => `${r.receivedOutputKg} / ${r.returnedScrapKg} / ${r.processLossKg}` },
    { key: 'bal', header: 'At Job Worker (kg)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.balanceAtJobWorkerKg}</span> },
    { key: 'chg', header: 'Charges (₹)', align: 'right', render: (r) => r.totalCharges },
    { key: 'status', header: 'Status', render: (r) => <span className="rounded bg-[var(--surface-muted)] px-2 py-0.5 text-xs font-medium">{r.status}</span> },
    ...(canEdit
      ? [{
          key: 'act', header: 'Actions', align: 'right' as const,
          render: (r: JobWorkOrderDto) => (
            <div className="flex justify-end gap-1.5">
              {r.status !== 'RECONCILED' && (
                <button type="button" onClick={() => { setErrMsg(null); setIssueOrder(r); issueForm.reset({ issueDate: new Date().toISOString().slice(0, 10), fromWarehouseId: whQuery.data?.content.find((w) => w.warehouseType === 'RAW_GRAIN')?.id ?? '', quantityKg: r.plannedSendKg }); }} className="rounded border border-[var(--border)] px-2 py-1 text-xs">
                  Send Challan
                </button>
              )}
              {(r.status === 'ISSUED' || r.status === 'PARTIALLY_RECEIVED') && (
                <button type="button" onClick={() => { setErrMsg(null); setReceiveOrder(r); recvForm.reset({ receiptDate: new Date().toISOString().slice(0, 10), toWarehouseId: whQuery.data?.content.find((w) => w.warehouseType === 'BULK_FLOUR')?.id ?? '', outputQty: r.balanceAtJobWorkerKg, returnedScrapQty: '0.000', rejectedQty: '0.000', reconcileFinal: true, qualityStatus: 'PASSED', remarks: '' }); }} className="rounded bg-[var(--accent)] px-2 py-1 text-xs font-medium text-[var(--accent-fg)]">
                  Receive &amp; Reconcile
                </button>
              )}
            </div>
          ),
        }]
      : []),
  ];

  const virtualWarehouses = (whQuery.data?.content ?? []).filter((w) => w.warehouseType === 'VIRTUAL_JOB_WORKER');

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Outsourced Processing (Job Work)</h1>
          <p className="text-xs text-[var(--text-muted)]">Material remains company-owned at virtual job-worker locations until receipt &amp; reconciliation</p>
        </div>
        {canEdit && (
          <button type="button" onClick={() => {
            setErrMsg(null);
            const skus = skusQuery.data?.content ?? [];
            createForm.reset({
              orderDate: new Date().toISOString().slice(0, 10),
              jobWorkerId: vendorsQuery.data?.content[0]?.id ?? '',
              virtualWarehouseId: virtualWarehouses[0]?.id ?? '',
              inputSkuId: skus[0]?.id ?? '', outputSkuId: skus[1]?.id ?? skus[0]?.id ?? '',
              plannedSendKg: '500.000', jobWorkRatePerKg: '4.50', remarks: '',
            });
            setCreateOpen(true);
          }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
            <Plus className="h-4 w-4" aria-hidden="true" /> New Job-Work Order
          </button>
        )}
      </div>

      <DataTable caption="Outsourced job-work orders" rows={ordersQuery.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={ordersQuery.isLoading} />

      <ModalDialog open={createOpen} onClose={() => setCreateOpen(false)} title="New Outsourced Job-Work Order">
        <form onSubmit={createForm.handleSubmit((v) => createMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Order Date" required>{(id) => <TextInput id={id} type="date" {...createForm.register('orderDate')} />}</FormField>
            <FormField label="Job Worker" required>{(id) => <SelectInput id={id} {...createForm.register('jobWorkerId')}>{(vendorsQuery.data?.content ?? []).map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Virtual Location" required>{(id) => <SelectInput id={id} {...createForm.register('virtualWarehouseId')}>{virtualWarehouses.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Rate / kg (₹)" required>{(id) => <TextInput id={id} {...createForm.register('jobWorkRatePerKg')} />}</FormField>
            <FormField label="Input SKU" required>{(id) => <SelectInput id={id} {...createForm.register('inputSkuId')}>{(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Output SKU" required>{(id) => <SelectInput id={id} {...createForm.register('outputSkuId')}>{(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Planned Send (kg)" required>{(id) => <TextInput id={id} {...createForm.register('plannedSendKg')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setCreateOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Create Order</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(issueOrder)} onClose={() => setIssueOrder(null)} title={`Issue Challan — ${issueOrder?.orderNo}`}>
        <form onSubmit={issueForm.handleSubmit((v) => issueMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <FormField label="Issue Date" required>{(id) => <TextInput id={id} type="date" {...issueForm.register('issueDate')} />}</FormField>
          <FormField label="From Warehouse" required>{(id) => <SelectInput id={id} {...issueForm.register('fromWarehouseId')}>{(whQuery.data?.content ?? []).filter((w) => w.warehouseType !== 'VIRTUAL_JOB_WORKER').map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}</SelectInput>}</FormField>
          <FormField label="Quantity Sent (kg)" required>{(id) => <TextInput id={id} {...issueForm.register('quantityKg')} />}</FormField>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setIssueOrder(null)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Issue Challan</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(receiveOrder)} onClose={() => setReceiveOrder(null)} title={`Receive & Reconcile — ${receiveOrder?.orderNo}`}>
        <form onSubmit={recvForm.handleSubmit((v) => recvMut.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="rounded bg-[var(--surface-muted)] p-2.5 text-xs">Balance at Job Worker: <strong>{receiveOrder?.balanceAtJobWorkerKg} kg</strong></div>
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Receipt Date" required>{(id) => <TextInput id={id} type="date" {...recvForm.register('receiptDate')} />}</FormField>
            <FormField label="To Warehouse" required>{(id) => <SelectInput id={id} {...recvForm.register('toWarehouseId')}>{(whQuery.data?.content ?? []).filter((w) => w.warehouseType !== 'VIRTUAL_JOB_WORKER').map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Output Received (kg)" required>{(id) => <TextInput id={id} {...recvForm.register('outputQty')} />}</FormField>
            <FormField label="Returned Scrap (kg)" required>{(id) => <TextInput id={id} {...recvForm.register('returnedScrapQty')} />}</FormField>
            <FormField label="Rejected (kg)" required>{(id) => <TextInput id={id} {...recvForm.register('rejectedQty')} />}</FormField>
            <FormField label="QC Status" required>{(id) => <SelectInput id={id} {...recvForm.register('qualityStatus')}><option value="PASSED">PASSED</option><option value="HOLD">HOLD</option><option value="REJECTED">REJECTED</option></SelectInput>}</FormField>
          </div>
          <label className="flex items-center gap-2 text-xs font-medium"><input type="checkbox" {...recvForm.register('reconcileFinal')} /> Reconcile remaining balance as process loss &amp; close</label>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setReceiveOrder(null)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Post Receipt</button></div>
        </form>
      </ModalDialog>
    </div>
  );
}
