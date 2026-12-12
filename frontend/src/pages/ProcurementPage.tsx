import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Check, Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type {
  FarmerDto,
  GrnDto,
  PageResponse,
  PoDto,
  PurchaseInvoiceDto,
  SkuDto,
  TaxRateDto,
  WarehouseDto,
} from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function ProcurementPage() {
  const { hasAnyRole } = useAuth();
  const canPurchase = hasAnyRole('ADMIN', 'PURCHASE');
  const canReceive = hasAnyRole('ADMIN', 'PURCHASE', 'STOREKEEPER');
  const canInvoice = hasAnyRole('ADMIN', 'PURCHASE', 'ACCOUNTS');
  const qc = useQueryClient();
  const [tab, setTab] = useState<'orders' | 'grns' | 'invoices' | 'discrepancies'>('orders');
  const [poModal, setPoModal] = useState(false);
  const [grnModal, setGrnModal] = useState(false);
  const [invModal, setInvModal] = useState(false);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const ordersQuery = useQuery({ queryKey: ['pos'], queryFn: () => apiFetch<PageResponse<PoDto>>('/procurement/orders?size=50') });
  const grnsQuery = useQuery({ queryKey: ['grns'], queryFn: () => apiFetch<PageResponse<GrnDto>>('/procurement/grns?size=50') });
  const invoicesQuery = useQuery({ queryKey: ['pinvs'], queryFn: () => apiFetch<PageResponse<PurchaseInvoiceDto>>('/procurement/invoices?size=50') });
  const discQuery = useQuery({
    queryKey: ['proc-disc'],
    queryFn: () => apiFetch<{ pendingReceipts: any[]; pendingInvoices: any[]; rateVarianceInvoices: PurchaseInvoiceDto[] }>('/procurement/discrepancies'),
  });
  const vendorsQuery = useQuery({ queryKey: ['farmers-all'], queryFn: () => apiFetch<PageResponse<FarmerDto>>('/masters/farmers?size=100') });
  const whQuery = useQuery({ queryKey: ['warehouses-all'], queryFn: () => apiFetch<PageResponse<WarehouseDto>>('/masters/warehouses?size=50') });
  const skusQuery = useQuery({ queryKey: ['skus-all'], queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100') });
  const taxQuery = useQuery({ queryKey: ['tax-all'], queryFn: () => apiFetch<PageResponse<TaxRateDto>>('/masters/tax-rates?size=50') });

  const poForm = useForm({
    defaultValues: {
      poDate: new Date().toISOString().slice(0, 10),
      vendorId: '', warehouseId: '', skuId: '', orderedQty: '500.000', unitRate: '70.00', taxRateId: '', remarks: '',
    },
  });
  const grnForm = useForm({
    defaultValues: {
      receiptDate: new Date().toISOString().slice(0, 10),
      vendorId: '', poId: '', warehouseId: '', vehicleNo: '', weighbridgeSlipNo: '',
      skuId: '', bagCount: 10, receivedQty: '500.000', unitRate: '70.00', moisturePercent: '10.500', batchNumber: '',
    },
  });
  const invForm = useForm({
    defaultValues: {
      vendorInvoiceNo: '', invoiceDate: new Date().toISOString().slice(0, 10),
      vendorId: '', grnId: '', skuId: '', quantity: '500.000', rate: '70.00', taxRateId: '',
      freightAmount: '0.00', otherCharges: '0.00',
    },
  });

  const createPo = useMutation({
    mutationFn: (v: any) => apiFetch('/procurement/orders', {
      method: 'POST',
      body: JSON.stringify({
        poDate: v.poDate, vendorId: v.vendorId, warehouseId: v.warehouseId, remarks: v.remarks,
        lines: [{ skuId: v.skuId, orderedQty: v.orderedQty, unitRate: v.unitRate, taxRateId: v.taxRateId }],
      }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['pos'] }); qc.invalidateQueries({ queryKey: ['proc-disc'] }); setPoModal(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to create PO'),
  });

  const approvePo = useMutation({
    mutationFn: (id: string) => apiFetch(`/procurement/orders/${id}/approve`, { method: 'POST' }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['pos'] }); qc.invalidateQueries({ queryKey: ['proc-disc'] }); },
  });

  const createGrn = useMutation({
    mutationFn: (v: any) => apiFetch('/procurement/grns', {
      method: 'POST',
      body: JSON.stringify({
        receiptDate: v.receiptDate, vendorId: v.vendorId, poId: v.poId || null,
        warehouseId: v.warehouseId, vehicleNo: v.vehicleNo, weighbridgeSlipNo: v.weighbridgeSlipNo,
        lines: [{
          skuId: v.skuId, bagCount: Number(v.bagCount), receivedQty: v.receivedQty,
          rejectedQty: '0.000', unitRate: v.unitRate, moisturePercent: v.moisturePercent,
          batchNumber: v.batchNumber || undefined,
        }],
      }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['grns'] }); setGrnModal(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to create GRN'),
  });

  const postGrn = useMutation({
    mutationFn: (id: string) => apiFetch(`/procurement/grns/${id}/post`, {
      method: 'POST',
      body: JSON.stringify({ qcStatus: 'PASSED', qcRemarks: 'Incoming QC approved' }),
    }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['grns'] });
      qc.invalidateQueries({ queryKey: ['pos'] });
      qc.invalidateQueries({ queryKey: ['proc-disc'] });
    },
  });

  const createInv = useMutation({
    mutationFn: (v: any) => apiFetch('/procurement/invoices', {
      method: 'POST',
      body: JSON.stringify({
        vendorInvoiceNo: v.vendorInvoiceNo, invoiceDate: v.invoiceDate, vendorId: v.vendorId,
        grnId: v.grnId || null, interState: false, freightAmount: v.freightAmount, otherCharges: v.otherCharges,
        lines: [{ skuId: v.skuId, quantity: v.quantity, rate: v.rate, taxRateId: v.taxRateId }],
      }),
    }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['pinvs'] }); qc.invalidateQueries({ queryKey: ['proc-disc'] }); setInvModal(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to post invoice'),
  });

  const poCols: ColumnDef<PoDto>[] = [
    { key: 'poNo', header: 'PO No', render: (r) => <span className="font-mono text-xs font-medium">{r.poNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.poDate },
    { key: 'vendor', header: 'Vendor', render: (r) => r.vendorName },
    { key: 'wh', header: 'Warehouse', render: (r) => r.warehouseCode },
    { key: 'status', header: 'Status', render: (r) => <span className="rounded bg-[var(--surface-muted)] px-2 py-0.5 text-xs font-medium">{r.status}</span> },
    { key: 'total', header: 'Total (₹)', align: 'right', render: (r) => r.totalAmount },
    {
      key: 'act', header: 'Action', align: 'right',
      render: (r) => r.status === 'DRAFT' && canPurchase ? (
        <button type="button" onClick={() => approvePo.mutate(r.id)} className="inline-flex items-center gap-1 rounded border border-[var(--border)] px-2.5 py-1 text-xs font-medium">
          <Check className="h-3 w-3" aria-hidden="true" /> Approve
        </button>
      ) : <span className="text-xs text-[var(--text-muted)]">—</span>,
    },
  ];

  const grnCols: ColumnDef<GrnDto>[] = [
    { key: 'grnNo', header: 'GRN No', render: (r) => <span className="font-mono text-xs font-medium">{r.grnNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.receiptDate },
    { key: 'vendor', header: 'Vendor', render: (r) => r.vendorName },
    { key: 'po', header: 'PO Ref', render: (r) => r.poNo || 'Direct' },
    { key: 'qc', header: 'QC', render: (r) => r.qcStatus },
    { key: 'status', header: 'Status', render: (r) => r.status },
    {
      key: 'act', header: 'Action', align: 'right',
      render: (r) => r.status === 'DRAFT' && canReceive ? (
        <button type="button" onClick={() => postGrn.mutate(r.id)} className="rounded bg-[var(--accent)] px-2.5 py-1 text-xs font-medium text-[var(--accent-fg)]">
          Pass QC &amp; Post
        </button>
      ) : <span className="text-xs text-[var(--text-muted)]">{r.lines.map((l) => l.batchNumber).join(', ')}</span>,
    },
  ];

  const invCols: ColumnDef<PurchaseInvoiceDto>[] = [
    { key: 'invNo', header: 'Invoice No', render: (r) => <span className="font-mono text-xs font-medium">{r.invoiceNo}</span> },
    { key: 'vInv', header: 'Vendor Inv', render: (r) => r.vendorInvoiceNo },
    { key: 'date', header: 'Date / Due', render: (r) => `${r.invoiceDate} → ${r.dueDate}` },
    { key: 'vendor', header: 'Vendor', render: (r) => r.vendorName },
    { key: 'total', header: 'Total (₹)', align: 'right', render: (r) => r.totalAmount },
    { key: 'out', header: 'Due (₹)', align: 'right', render: (r) => r.outstandingAmount },
    { key: 'status', header: 'Status', render: (r) => `${r.status}${r.hasRateDiscrepancy ? ' (Rate Var!)' : ''}` },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Purchase &amp; Goods Receipt</h1>
          <p className="text-xs text-[var(--text-muted)]">POs, Weighbridge GRN + QC, Purchase Invoices with GST &amp; Discrepancy Tracking</p>
        </div>
        <div className="flex flex-wrap gap-2">
          {canPurchase && (
            <button type="button" onClick={() => {
              setErrMsg(null);
              poForm.reset({
                poDate: new Date().toISOString().slice(0, 10),
                vendorId: vendorsQuery.data?.content[0]?.id ?? '',
                warehouseId: whQuery.data?.content[0]?.id ?? '',
                skuId: skusQuery.data?.content[0]?.id ?? '',
                orderedQty: '500.000', unitRate: '70.00',
                taxRateId: taxQuery.data?.content[0]?.id ?? '', remarks: '',
              });
              setPoModal(true);
            }} className="inline-flex items-center gap-1 rounded-md border border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-xs font-medium">
              <Plus className="h-3.5 w-3.5" aria-hidden="true" /> New PO
            </button>
          )}
          {canReceive && (
            <button type="button" onClick={() => {
              setErrMsg(null);
              grnForm.reset({
                receiptDate: new Date().toISOString().slice(0, 10),
                vendorId: vendorsQuery.data?.content[0]?.id ?? '', poId: '',
                warehouseId: whQuery.data?.content[0]?.id ?? '',
                vehicleNo: '', weighbridgeSlipNo: '',
                skuId: skusQuery.data?.content[0]?.id ?? '',
                bagCount: 10, receivedQty: '500.000', unitRate: '70.00', moisturePercent: '10.500', batchNumber: '',
              });
              setGrnModal(true);
            }} className="inline-flex items-center gap-1 rounded-md border border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-xs font-medium">
              <Plus className="h-3.5 w-3.5" aria-hidden="true" /> New GRN
            </button>
          )}
          {canInvoice && (
            <button type="button" onClick={() => {
              setErrMsg(null);
              invForm.reset({
                vendorInvoiceNo: '', invoiceDate: new Date().toISOString().slice(0, 10),
                vendorId: vendorsQuery.data?.content[0]?.id ?? '', grnId: '',
                skuId: skusQuery.data?.content[0]?.id ?? '',
                quantity: '500.000', rate: '70.00',
                taxRateId: taxQuery.data?.content[0]?.id ?? '', freightAmount: '0.00', otherCharges: '0.00',
              });
              setInvModal(true);
            }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
              <Plus className="h-3.5 w-3.5" aria-hidden="true" /> Post Purchase Invoice
            </button>
          )}
        </div>
      </div>

      <div role="tablist" className="inline-flex flex-wrap rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-0.5 text-xs">
        {([
          ['orders', `Purchase Orders (${ordersQuery.data?.totalElements ?? 0})`],
          ['grns', `GRNs & QC (${grnsQuery.data?.totalElements ?? 0})`],
          ['invoices', `Invoices (${invoicesQuery.data?.totalElements ?? 0})`],
          ['discrepancies', `Discrepancies (${(discQuery.data?.pendingReceipts.length ?? 0) + (discQuery.data?.pendingInvoices.length ?? 0)})`],
        ] as const).map(([key, label]) => (
          <button key={key} role="tab" type="button" aria-selected={tab === key} onClick={() => setTab(key)} className={`rounded-md px-3 py-1.5 font-medium ${tab === key ? 'bg-[var(--surface)] text-[var(--text)]' : 'text-[var(--text-muted)]'}`}>
            {label}
          </button>
        ))}
      </div>

      {tab === 'orders' && <DataTable caption="Purchase orders" rows={ordersQuery.data?.content ?? []} columns={poCols} rowKey={(r) => r.id} isLoading={ordersQuery.isLoading} />}
      {tab === 'grns' && <DataTable caption="Goods receipt notes" rows={grnsQuery.data?.content ?? []} columns={grnCols} rowKey={(r) => r.id} isLoading={grnsQuery.isLoading} />}
      {tab === 'invoices' && <DataTable caption="Purchase invoices" rows={invoicesQuery.data?.content ?? []} columns={invCols} rowKey={(r) => r.id} isLoading={invoicesQuery.isLoading} />}
      {tab === 'discrepancies' && (
        <div className="grid gap-4 lg:grid-cols-2">
          <div className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4 space-y-2">
            <h2 className="text-sm font-semibold">Ordered But Not Received (PO Pending)</h2>
            {(discQuery.data?.pendingReceipts ?? []).length === 0 ? <p className="text-xs text-[var(--text-muted)]">No pending PO receipts.</p> : (
              <ul className="space-y-1 text-xs">
                {discQuery.data?.pendingReceipts.map((p, i) => (
                  <li key={i} className="flex justify-between border-b border-[var(--border)] py-1">
                    <span>{p.poNo} — {p.vendorName} ({p.skuCode})</span>
                    <span className="font-mono">{p.pendingQty} kg pending</span>
                  </li>
                ))}
              </ul>
            )}
          </div>
          <div className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4 space-y-2">
            <h2 className="text-sm font-semibold">Received But Not Invoiced (GRN Pending)</h2>
            {(discQuery.data?.pendingInvoices ?? []).length === 0 ? <p className="text-xs text-[var(--text-muted)]">No un-invoiced GRNs.</p> : (
              <ul className="space-y-1 text-xs">
                {discQuery.data?.pendingInvoices.map((g, i) => (
                  <li key={i} className="flex justify-between border-b border-[var(--border)] py-1">
                    <span>{g.grnNo} — {g.vendorName} ({g.skuCode})</span>
                    <span className="font-mono">{g.pendingQty} kg unbilled</span>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      )}

      <ModalDialog open={poModal} onClose={() => setPoModal(false)} title="Create Purchase Order">
        <form onSubmit={poForm.handleSubmit((v) => createPo.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="PO Date" required>{(id) => <TextInput id={id} type="date" {...poForm.register('poDate')} />}</FormField>
            <FormField label="Vendor" required>{(id) => <SelectInput id={id} {...poForm.register('vendorId')}>{(vendorsQuery.data?.content ?? []).map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Warehouse" required>{(id) => <SelectInput id={id} {...poForm.register('warehouseId')}>{(whQuery.data?.content ?? []).map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Material SKU" required>{(id) => <SelectInput id={id} {...poForm.register('skuId')}>{(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Ordered Qty" required>{(id) => <TextInput id={id} {...poForm.register('orderedQty')} />}</FormField>
            <FormField label="Unit Rate (₹)" required>{(id) => <TextInput id={id} {...poForm.register('unitRate')} />}</FormField>
            <FormField label="GST Slab" required>{(id) => <SelectInput id={id} {...poForm.register('taxRateId')}>{(taxQuery.data?.content ?? []).map((t) => <option key={t.id} value={t.id}>{t.code} ({t.igstPercent}%)</option>)}</SelectInput>}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setPoModal(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Create PO</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={grnModal} onClose={() => setGrnModal(false)} title="Create Goods Receipt Note (GRN)">
        <form onSubmit={grnForm.handleSubmit((v) => createGrn.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Receipt Date" required>{(id) => <TextInput id={id} type="date" {...grnForm.register('receiptDate')} />}</FormField>
            <FormField label="Vendor" required>{(id) => <SelectInput id={id} {...grnForm.register('vendorId')}>{(vendorsQuery.data?.content ?? []).map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Warehouse" required>{(id) => <SelectInput id={id} {...grnForm.register('warehouseId')}>{(whQuery.data?.content ?? []).map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Material SKU" required>{(id) => <SelectInput id={id} {...grnForm.register('skuId')}>{(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Received Weight (kg)" required>{(id) => <TextInput id={id} {...grnForm.register('receivedQty')} />}</FormField>
            <FormField label="50 kg Bag Count">{(id) => <TextInput id={id} type="number" {...grnForm.register('bagCount')} />}</FormField>
            <FormField label="Rate / kg (₹)" required>{(id) => <TextInput id={id} {...grnForm.register('unitRate')} />}</FormField>
            <FormField label="Moisture %">{(id) => <TextInput id={id} {...grnForm.register('moisturePercent')} />}</FormField>
            <FormField label="Vehicle No">{(id) => <TextInput id={id} {...grnForm.register('vehicleNo')} />}</FormField>
            <FormField label="Batch / Lot No (optional)">{(id) => <TextInput id={id} placeholder="Auto-generated if blank" {...grnForm.register('batchNumber')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setGrnModal(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Save Draft GRN</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={invModal} onClose={() => setInvModal(false)} title="Post Purchase Invoice">
        <form onSubmit={invForm.handleSubmit((v) => createInv.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Vendor Invoice No" required>{(id) => <TextInput id={id} {...invForm.register('vendorInvoiceNo')} />}</FormField>
            <FormField label="Invoice Date" required>{(id) => <TextInput id={id} type="date" {...invForm.register('invoiceDate')} />}</FormField>
            <FormField label="Vendor" required>{(id) => <SelectInput id={id} {...invForm.register('vendorId')}>{(vendorsQuery.data?.content ?? []).map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}</SelectInput>}</FormField>
            <FormField label="SKU" required>{(id) => <SelectInput id={id} {...invForm.register('skuId')}>{(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Quantity" required>{(id) => <TextInput id={id} {...invForm.register('quantity')} />}</FormField>
            <FormField label="Rate (₹)" required>{(id) => <TextInput id={id} {...invForm.register('rate')} />}</FormField>
            <FormField label="GST Slab" required>{(id) => <SelectInput id={id} {...invForm.register('taxRateId')}>{(taxQuery.data?.content ?? []).map((t) => <option key={t.id} value={t.id}>{t.code} ({t.igstPercent}%)</option>)}</SelectInput>}</FormField>
            <FormField label="Freight (₹)">{(id) => <TextInput id={id} {...invForm.register('freightAmount')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setInvModal(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Post &amp; Journal</button></div>
        </form>
      </ModalDialog>
    </div>
  );
}
