import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type {
  FarmerDto,
  PackagingJobWorkOrderDto,
  PageResponse,
  SkuDto,
  WarehouseDto,
} from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function PackagingJobWorkPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'PACKAGING', 'PRODUCTION', 'PURCHASE', 'STOREKEEPER');
  const qc = useQueryClient();
  const [createOpen, setCreateOpen] = useState(false);
  const [issueOrder, setIssueOrder] = useState<PackagingJobWorkOrderDto | null>(null);
  const [receiveOrder, setReceiveOrder] = useState<PackagingJobWorkOrderDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const ordersQuery = useQuery({
    queryKey: ['pkg-jw-orders'],
    queryFn: () => apiFetch<PageResponse<PackagingJobWorkOrderDto>>('/packaging-jobwork/orders?size=50'),
  });
  const vendorsQuery = useQuery({ queryKey: ['farmers-all'], queryFn: () => apiFetch<PageResponse<FarmerDto>>('/masters/farmers?size=100') });
  const whQuery = useQuery({ queryKey: ['wh-all'], queryFn: () => apiFetch<PageResponse<WarehouseDto>>('/masters/warehouses?size=50') });
  const skusQuery = useQuery({ queryKey: ['skus-all'], queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100') });

  const createForm = useForm({
    defaultValues: {
      orderDate: new Date().toISOString().slice(0, 10),
      contractorId: '',
      virtualWarehouseId: '',
      bulkSkuId: '',
      targetSkuId: '',
      plannedBulkKg: '200.000',
      ratePerPack: '3.00',
      remarks: '',
    },
  });
  const issueForm = useForm({
    defaultValues: {
      issueDate: new Date().toISOString().slice(0, 10),
      bulkFromWarehouseId: '',
      bulkQtyKg: '200.000',
      packagingSkuId: '',
      packagingFromWarehouseId: '',
      packagingUnits: '400.000',
    },
  });
  const recvForm = useForm({
    defaultValues: {
      receiptDate: new Date().toISOString().slice(0, 10),
      fgWarehouseId: '',
      bulkReturnWarehouseId: '',
      packagingReturnWarehouseId: '',
      packagingSkuId: '',
      packsReceived: '390',
      returnedBulkKg: '0.000',
      returnedPkgQty: '0.000',
      damagedPkgQty: '0.000',
      reconcileFinal: true,
      qualityStatus: 'PASSED',
      remarks: '',
    },
  });

  const createMut = useMutation({
    mutationFn: (v: any) => apiFetch('/packaging-jobwork/orders', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['pkg-jw-orders'] }); setCreateOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to create order'),
  });

  const issueMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/packaging-jobwork/orders/${issueOrder!.id}/issue`, {
      method: 'POST',
      body: JSON.stringify({
        ...v,
        packagingSkuId: v.packagingSkuId || null,
        packagingFromWarehouseId: v.packagingFromWarehouseId || null,
      }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['pkg-jw-orders'] }); qc.invalidateQueries({ queryKey: ['fg-summary'] }); setIssueOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Challan issue failed'),
  });

  const recvMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/packaging-jobwork/orders/${receiveOrder!.id}/receive`, {
      method: 'POST',
      body: JSON.stringify({
        ...v,
        packsReceived: Number(v.packsReceived),
        bulkReturnWarehouseId: v.bulkReturnWarehouseId || null,
        packagingReturnWarehouseId: v.packagingReturnWarehouseId || null,
        packagingSkuId: v.packagingSkuId || null,
      }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['pkg-jw-orders'] }); qc.invalidateQueries({ queryKey: ['fg-summary'] }); setReceiveOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Receipt failed'),
  });

  const warehouses = whQuery.data?.content ?? [];
  const skus = skusQuery.data?.content ?? [];
  const pkgSkus = skus.filter((s) => s.itemType === 'PACKAGING_MATERIAL');
  const fgSkus = skus.filter((s) => s.itemType === 'FINISHED_GOOD');
  const virtualWhs = warehouses.filter((w) => w.warehouseType === 'VIRTUAL_JOB_WORKER');

  const columns: ColumnDef<PackagingJobWorkOrderDto>[] = [
    { key: 'no', header: 'Order No', render: (r) => <span className="font-mono text-xs font-medium">{r.orderNo}</span> },
    { key: 'contractor', header: 'Contractor', render: (r) => r.contractorName },
    { key: 'flow', header: 'Bulk → Pack', render: (r) => `${r.bulkSkuCode} → ${r.targetSkuCode} (${r.packWeightKg} kg)` },
    { key: 'sent', header: 'Sent (kg / Pouches)', align: 'right', render: (r) => `${r.bulkSentKg} / ${r.packagingSentUnits}` },
    { key: 'rec', header: 'Packs Rec / Loss', align: 'right', render: (r) => `${r.receivedPackCount} (${r.receivedEquivalentKg} kg) / ${r.processLossKg} kg` },
    { key: 'bal', header: 'At Contractor (kg / Pkg)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.bulkBalanceAtContractorKg} / {r.packagingBalanceAtContractorUnits}</span> },
    { key: 'chg', header: 'Charges (₹)', align: 'right', render: (r) => r.totalCharges },
    { key: 'status', header: 'Status', render: (r) => <span className="rounded bg-[var(--surface-muted)] px-2 py-0.5 text-xs font-medium">{r.status}</span> },
    ...(canEdit
      ? [{
          key: 'act', header: 'Actions', align: 'right' as const,
          render: (r: PackagingJobWorkOrderDto) => (
            <div className="flex justify-end gap-1.5">
              {r.status !== 'RECONCILED' && (
                <button
                  type="button"
                  onClick={() => {
                    setErrMsg(null);
                    setIssueOrder(r);
                    issueForm.reset({
                      issueDate: new Date().toISOString().slice(0, 10),
                      bulkFromWarehouseId: warehouses.find((w) => w.warehouseType === 'BULK_FLOUR')?.id ?? '',
                      bulkQtyKg: r.plannedBulkKg,
                      packagingSkuId: pkgSkus[0]?.id ?? '',
                      packagingFromWarehouseId: warehouses.find((w) => w.warehouseType === 'PACKAGING_STORE')?.id ?? '',
                      packagingUnits: String(Math.floor(Number(r.plannedBulkKg) / Number(r.packWeightKg || 1))),
                    });
                  }}
                  className="rounded border border-[var(--border)] px-2 py-1 text-xs"
                >
                  Send Challan
                </button>
              )}
              {(r.status === 'ISSUED' || r.status === 'PARTIALLY_RECEIVED') && (
                <button
                  type="button"
                  onClick={() => {
                    setErrMsg(null);
                    setReceiveOrder(r);
                    const estPacks = Math.floor(Number(r.bulkBalanceAtContractorKg) / Number(r.packWeightKg || 1));
                    recvForm.reset({
                      receiptDate: new Date().toISOString().slice(0, 10),
                      fgWarehouseId: warehouses.find((w) => w.warehouseType === 'FINISHED_GOODS')?.id ?? '',
                      bulkReturnWarehouseId: warehouses.find((w) => w.warehouseType === 'BULK_FLOUR')?.id ?? '',
                      packagingReturnWarehouseId: warehouses.find((w) => w.warehouseType === 'PACKAGING_STORE')?.id ?? '',
                      packagingSkuId: pkgSkus[0]?.id ?? '',
                      packsReceived: String(estPacks),
                      returnedBulkKg: '0.000',
                      returnedPkgQty: '0.000',
                      damagedPkgQty: '0.000',
                      reconcileFinal: true,
                      qualityStatus: 'PASSED',
                      remarks: '',
                    });
                  }}
                  className="rounded bg-[var(--accent)] px-2 py-1 text-xs font-medium text-[var(--accent-fg)]"
                >
                  Receive FG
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
          <h1 className="text-lg font-semibold">Outsourced Packaging Job-Work</h1>
          <p className="text-xs text-[var(--text-muted)]">
            Track bulk flour &amp; packaging pouches sent to external packaging contractors, finished packs received, damaged pouches, and charges.
          </p>
        </div>
        {canEdit && (
          <button
            type="button"
            onClick={() => {
              setErrMsg(null);
              createForm.reset({
                orderDate: new Date().toISOString().slice(0, 10),
                contractorId: vendorsQuery.data?.content.find((v) => v.vendorType === 'JOB_WORKER')?.id ?? '',
                virtualWarehouseId: virtualWhs[0]?.id ?? '',
                bulkSkuId: skus.find((s) => s.itemType === 'SEMI_FINISHED')?.id ?? '',
                targetSkuId: fgSkus[0]?.id ?? '',
                plannedBulkKg: '200.000',
                ratePerPack: '3.00',
                remarks: '',
              });
              setCreateOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--accent)] px-3 py-1.5 text-sm font-medium text-[var(--accent-fg)]"
          >
            <Plus className="h-4 w-4" aria-hidden="true" /> New Packaging Job-Work
          </button>
        )}
      </div>

      {errMsg && <p className="rounded-lg bg-[var(--danger)]/10 px-3 py-2 text-sm text-[var(--danger)]">{errMsg}</p>}

      <DataTable
        caption="Outsourced packaging job-work orders"
        columns={columns}
        rows={ordersQuery.data?.content ?? []}
        rowKey={(r) => r.id}
        isLoading={ordersQuery.isLoading}
        emptyMessage="No outsourced packaging orders yet."
      />

      <ModalDialog open={createOpen} onClose={() => setCreateOpen(false)} title="New Outsourced Packaging Order">
        <form onSubmit={createForm.handleSubmit((v) => createMut.mutate(v))} className="space-y-3">
          {errMsg && <p className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</p>}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Order Date" required>{(id) => <TextInput id={id} type="date" {...createForm.register('orderDate')} />}</FormField>
            <FormField label="Packaging Contractor" required>{(id) => (
              <SelectInput id={id} {...createForm.register('contractorId')}>
                {(vendorsQuery.data?.content ?? []).map((v) => <option key={v.id} value={v.id}>{v.name} ({v.vendorType})</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Virtual Job-Worker Warehouse" required>{(id) => (
              <SelectInput id={id} {...createForm.register('virtualWarehouseId')}>
                {virtualWhs.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Rate per Pack (₹)" required>{(id) => <TextInput id={id} {...createForm.register('ratePerPack')} />}</FormField>
            <FormField label="Bulk SKU" required>{(id) => (
              <SelectInput id={id} {...createForm.register('bulkSkuId')}>
                {skus.map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Target Pack SKU" required>{(id) => (
              <SelectInput id={id} {...createForm.register('targetSkuId')}>
                {fgSkus.map((s) => <option key={s.id} value={s.id}>{s.code} ({s.packWeightKg} kg)</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Planned Bulk (kg)" required>{(id) => <TextInput id={id} {...createForm.register('plannedBulkKg')} />}</FormField>
            <FormField label="Remarks">{(id) => <TextInput id={id} {...createForm.register('remarks')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setCreateOpen(false)} className="rounded-lg border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button>
            <button type="submit" disabled={createMut.isPending} className="rounded-lg bg-[var(--accent)] px-4 py-1.5 text-sm font-medium text-[var(--accent-fg)]">Create Order</button>
          </div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(issueOrder)} onClose={() => setIssueOrder(null)} title={`Send Bulk & Pouches — ${issueOrder?.orderNo ?? ''}`}>
        <form onSubmit={issueForm.handleSubmit((v) => issueMut.mutate(v))} className="space-y-3">
          {errMsg && <p className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</p>}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Challan Date" required>{(id) => <TextInput id={id} type="date" {...issueForm.register('issueDate')} />}</FormField>
            <FormField label="Bulk Source Warehouse" required>{(id) => (
              <SelectInput id={id} {...issueForm.register('bulkFromWarehouseId')}>
                {warehouses.filter((w) => w.warehouseType !== 'VIRTUAL_JOB_WORKER').map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Bulk Qty Sent (kg)" required>{(id) => <TextInput id={id} {...issueForm.register('bulkQtyKg')} />}</FormField>
            <FormField label="Packaging SKU (Pouches)">{(id) => (
              <SelectInput id={id} {...issueForm.register('packagingSkuId')}>
                <option value="">None</option>
                {pkgSkus.map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Packaging Store Warehouse">{(id) => (
              <SelectInput id={id} {...issueForm.register('packagingFromWarehouseId')}>
                <option value="">Select store</option>
                {warehouses.filter((w) => w.warehouseType !== 'VIRTUAL_JOB_WORKER').map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Pouches Sent (units)">{(id) => <TextInput id={id} {...issueForm.register('packagingUnits')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setIssueOrder(null)} className="rounded-lg border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button>
            <button type="submit" disabled={issueMut.isPending} className="rounded-lg bg-[var(--accent)] px-4 py-1.5 text-sm font-medium text-[var(--accent-fg)]">Issue Challan</button>
          </div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(receiveOrder)} onClose={() => setReceiveOrder(null)} title={`Receive Packed FG — ${receiveOrder?.orderNo ?? ''}`}>
        <form onSubmit={recvForm.handleSubmit((v) => recvMut.mutate(v))} className="space-y-3">
          {errMsg && <p className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</p>}
          <p className="rounded bg-[var(--surface-muted)] p-2 text-xs">
            Contractor Balance — Bulk: <strong className="font-mono">{receiveOrder?.bulkBalanceAtContractorKg} kg</strong> · Pouches:{' '}
            <strong className="font-mono">{receiveOrder?.packagingBalanceAtContractorUnits}</strong>
          </p>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Receipt Date" required>{(id) => <TextInput id={id} type="date" {...recvForm.register('receiptDate')} />}</FormField>
            <FormField label="Target FG Warehouse" required>{(id) => (
              <SelectInput id={id} {...recvForm.register('fgWarehouseId')}>
                {warehouses.filter((w) => w.warehouseType !== 'VIRTUAL_JOB_WORKER').map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Packed Qty Received (packs)" required>{(id) => <TextInput id={id} type="number" {...recvForm.register('packsReceived')} />}</FormField>
            <FormField label="Unused Bulk Returned (kg)">{(id) => <TextInput id={id} {...recvForm.register('returnedBulkKg')} />}</FormField>
            <FormField label="Packaging SKU (for reconciliation)">{(id) => (
              <SelectInput id={id} {...recvForm.register('packagingSkuId')}>
                <option value="">None</option>
                {pkgSkus.map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Unused Pouches Returned">{(id) => <TextInput id={id} {...recvForm.register('returnedPkgQty')} />}</FormField>
            <FormField label="Damaged / Wastage Pouches">{(id) => <TextInput id={id} {...recvForm.register('damagedPkgQty')} />}</FormField>
            <FormField label="QC Status" required>{(id) => (
              <SelectInput id={id} {...recvForm.register('qualityStatus')}>
                <option value="PASSED">PASSED (Release FG)</option>
                <option value="HOLD">HOLD (Hold Batch)</option>
                <option value="REJECTED">REJECTED</option>
              </SelectInput>
            )}</FormField>
          </div>
          <label className="flex items-center gap-2 text-xs">
            <input type="checkbox" {...recvForm.register('reconcileFinal')} />
            Final reconciliation (compute process loss &amp; close contractor balance)
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setReceiveOrder(null)} className="rounded-lg border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button>
            <button type="submit" disabled={recvMut.isPending} className="rounded-lg bg-[var(--accent)] px-4 py-1.5 text-sm font-medium text-[var(--accent-fg)]">Receive &amp; Reconcile</button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
