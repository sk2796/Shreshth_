import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { CheckCircle2, FileDown, Plus, Truck } from 'lucide-react';
import { apiFetch, ApiError, downloadAuthorizedFile } from '../lib/api';
import { useAuth } from '../lib/auth';
import type {
  CreditNoteDto,
  CustomerDto,
  DeliveryChallanDto,
  PageResponse,
  QuotationDto,
  SalesInvoiceDto,
  SalesOrderDto,
  SkuDto,
  TaxRateDto,
  WarehouseDto,
} from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function SalesPage() {
  const { hasAnyRole } = useAuth();
  const canSell = hasAnyRole('ADMIN', 'SALES', 'DISPATCH', 'ACCOUNTS', 'STOREKEEPER');
  const isAdmin = hasAnyRole('ADMIN');
  const qc = useQueryClient();
  const [tab, setTab] = useState<'quotes' | 'orders' | 'challans' | 'invoices' | 'returns'>('orders');
  const [quoteOpen, setQuoteOpen] = useState(false);
  const [orderOpen, setOrderOpen] = useState(false);
  const [dispatchOrder, setDispatchOrder] = useState<SalesOrderDto | null>(null);
  const [invOpen, setInvOpen] = useState(false);
  const [cnOpen, setCnOpen] = useState(false);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const quotesQuery = useQuery({ queryKey: ['sales-quotes'], queryFn: () => apiFetch<PageResponse<QuotationDto>>('/sales/quotations?size=50') });
  const ordersQuery = useQuery({ queryKey: ['sales-orders'], queryFn: () => apiFetch<PageResponse<SalesOrderDto>>('/sales/orders?size=50') });
  const challansQuery = useQuery({ queryKey: ['sales-challans'], queryFn: () => apiFetch<PageResponse<DeliveryChallanDto>>('/sales/challans?size=50') });
  const invoicesQuery = useQuery({ queryKey: ['sales-invoices'], queryFn: () => apiFetch<PageResponse<SalesInvoiceDto>>('/sales/invoices?size=50') });
  const cnQuery = useQuery({ queryKey: ['sales-cns'], queryFn: () => apiFetch<PageResponse<CreditNoteDto>>('/sales/credit-notes?size=50') });

  const customersQuery = useQuery({ queryKey: ['cust-all'], queryFn: () => apiFetch<PageResponse<CustomerDto>>('/masters/customers?size=100') });
  const skusQuery = useQuery({ queryKey: ['skus-all'], queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100') });
  const whQuery = useQuery({ queryKey: ['wh-all'], queryFn: () => apiFetch<PageResponse<WarehouseDto>>('/masters/warehouses?size=50') });
  const taxQuery = useQuery({ queryKey: ['tax-all'], queryFn: () => apiFetch<PageResponse<TaxRateDto>>('/masters/tax-rates?size=50') });

  const quoteForm = useForm({
    defaultValues: { quoteDate: new Date().toISOString().slice(0, 10), customerId: '', skuId: '', packs: '100', unitRate: '46.00', discountPct: '0.000', taxRateId: '' },
  });
  const orderForm = useForm({
    defaultValues: { orderDate: new Date().toISOString().slice(0, 10), customerId: '', warehouseId: '', skuId: '', packs: '50', unitRate: '46.00', discountPct: '0.000', taxRateId: '', remarks: '' },
  });
  const dispatchForm = useForm({
    defaultValues: { dispatchDate: new Date().toISOString().slice(0, 10), vehicleNo: 'MP-04-GC-1122', transporterName: 'Shreshth Transport', lrNo: '', packs: '50' },
  });
  const invForm = useForm({
    defaultValues: { invoiceDate: new Date().toISOString().slice(0, 10), customerId: '', challanId: '', skuId: '', packs: '50', unitRate: '46.00', taxRateId: '' },
  });
  const cnForm = useForm({
    defaultValues: { noteDate: new Date().toISOString().slice(0, 10), customerId: '', salesInvoiceId: '', skuId: '', warehouseId: '', conditionStatus: 'GOOD', packs: '5', unitRate: '46.00', reason: 'Damaged seal returned' },
  });

  const invalidateSales = () => {
    qc.invalidateQueries({ queryKey: ['sales-quotes'] });
    qc.invalidateQueries({ queryKey: ['sales-orders'] });
    qc.invalidateQueries({ queryKey: ['sales-challans'] });
    qc.invalidateQueries({ queryKey: ['sales-invoices'] });
    qc.invalidateQueries({ queryKey: ['sales-cns'] });
    qc.invalidateQueries({ queryKey: ['fg-summary'] });
  };

  const quoteMut = useMutation({
    mutationFn: (v: any) => apiFetch('/sales/quotations', {
      method: 'POST',
      body: JSON.stringify({
        quoteDate: v.quoteDate,
        customerId: v.customerId,
        lines: [{ skuId: v.skuId, packs: Number(v.packs), unitRate: v.unitRate, discountPct: v.discountPct, taxRateId: v.taxRateId || null }],
      }),
    }),
    onSuccess: () => { invalidateSales(); setQuoteOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Quote failed'),
  });

  const orderMut = useMutation({
    mutationFn: (v: any) => apiFetch('/sales/orders', {
      method: 'POST',
      body: JSON.stringify({
        orderDate: v.orderDate,
        customerId: v.customerId,
        warehouseId: v.warehouseId,
        remarks: v.remarks || null,
        lines: [{ skuId: v.skuId, packs: Number(v.packs), unitRate: v.unitRate, discountPct: v.discountPct, taxRateId: v.taxRateId || null }],
      }),
    }),
    onSuccess: () => { invalidateSales(); setOrderOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Order failed'),
  });

  const approveCreditMut = useMutation({
    mutationFn: (id: string) => apiFetch(`/sales/orders/${id}/approve-credit`, { method: 'POST', body: JSON.stringify({ comments: 'Approved by admin' }) }),
    onSuccess: invalidateSales,
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Credit override failed'),
  });

  const dispatchMut = useMutation({
    mutationFn: (v: any) => {
      const line = dispatchOrder!.lines[0];
      return apiFetch('/sales/challans', {
        method: 'POST',
        body: JSON.stringify({
          dispatchDate: v.dispatchDate,
          customerId: dispatchOrder!.customerId,
          salesOrderId: dispatchOrder!.id,
          warehouseId: dispatchOrder!.warehouseId,
          vehicleNo: v.vehicleNo,
          transporterName: v.transporterName,
          lrNo: v.lrNo || null,
          lines: [{ salesOrderLineId: line.id, skuId: line.skuId, packs: Number(v.packs) }],
        }),
      });
    },
    onSuccess: () => { invalidateSales(); setDispatchOrder(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Dispatch failed'),
  });

  const invMut = useMutation({
    mutationFn: (v: any) => apiFetch('/sales/invoices', {
      method: 'POST',
      body: JSON.stringify({
        invoiceDate: v.invoiceDate,
        customerId: v.customerId,
        challanId: v.challanId || null,
        lines: v.challanId ? [] : [{ skuId: v.skuId, packs: Number(v.packs), unitRate: v.unitRate, discountPct: '0.000', taxRateId: v.taxRateId || null }],
      }),
    }),
    onSuccess: () => { invalidateSales(); setInvOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Invoice failed'),
  });

  const cnMut = useMutation({
    mutationFn: (v: any) => apiFetch('/sales/credit-notes', {
      method: 'POST',
      body: JSON.stringify({
        noteDate: v.noteDate,
        customerId: v.customerId,
        salesInvoiceId: v.salesInvoiceId || null,
        reason: v.reason,
        lines: [{ skuId: v.skuId, warehouseId: v.warehouseId, conditionStatus: v.conditionStatus, packs: Number(v.packs), unitRate: v.unitRate }],
      }),
    }),
    onSuccess: () => { invalidateSales(); setCnOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Credit note failed'),
  });

  const customers = customersQuery.data?.content ?? [];
  const fgSkus = (skusQuery.data?.content ?? []).filter((s) => s.itemType === 'FINISHED_GOOD' || s.itemType === 'SEMI_FINISHED');
  const warehouses = whQuery.data?.content ?? [];
  const taxes = taxQuery.data?.content ?? [];

  const quoteCols: ColumnDef<QuotationDto>[] = [
    { key: 'no', header: 'Quote No', render: (r) => <span className="font-mono text-xs font-medium">{r.quoteNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.quoteDate },
    { key: 'cust', header: 'Customer', render: (r) => r.customerName },
    { key: 'total', header: 'Total (₹)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.totalAmount}</span> },
    { key: 'status', header: 'Status', render: (r) => r.status },
  ];

  const orderCols: ColumnDef<SalesOrderDto>[] = [
    { key: 'no', header: 'Order No', render: (r) => <span className="font-mono text-xs font-medium">{r.orderNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.orderDate },
    { key: 'cust', header: 'Customer', render: (r) => r.customerName },
    { key: 'wh', header: 'Warehouse', render: (r) => r.warehouseCode },
    { key: 'total', header: 'Total (₹)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.totalAmount}</span> },
    { key: 'status', header: 'Status', render: (r) => <span className="rounded bg-[var(--surface-muted)] px-2 py-0.5 text-xs font-medium">{r.status}</span> },
    ...(canSell
      ? [{
          key: 'act', header: 'Actions', align: 'right' as const,
          render: (r: SalesOrderDto) => (
            <div className="flex justify-end gap-1.5">
              {isAdmin && (r.creditOverridePending || r.discountOverridePending) && (
                <button type="button" onClick={() => approveCreditMut.mutate(r.id)} className="inline-flex items-center gap-1 rounded bg-amber-600 px-2 py-1 text-xs text-white">
                  <CheckCircle2 className="h-3 w-3" /> Approve Override
                </button>
              )}
              {(r.status === 'CONFIRMED' || r.status === 'PARTIALLY_DISPATCHED') && (
                <button
                  type="button"
                  onClick={() => {
                    setErrMsg(null);
                    setDispatchOrder(r);
                    const rem = r.lines[0] ? r.lines[0].orderedPacks - r.lines[0].dispatchedPacks : 1;
                    dispatchForm.reset({ dispatchDate: new Date().toISOString().slice(0, 10), vehicleNo: 'MP-04-GC-1122', transporterName: 'Shreshth Transport', lrNo: '', packs: String(rem) });
                  }}
                  className="inline-flex items-center gap-1 rounded bg-[var(--accent)] px-2 py-1 text-xs font-medium text-[var(--accent-fg)]"
                >
                  <Truck className="h-3 w-3" /> Dispatch FEFO
                </button>
              )}
            </div>
          ),
        }]
      : []),
  ];

  const challanCols: ColumnDef<DeliveryChallanDto>[] = [
    { key: 'no', header: 'Challan No', render: (r) => <span className="font-mono text-xs font-medium">{r.challanNo}</span> },
    { key: 'date', header: 'Dispatch Date', render: (r) => r.dispatchDate },
    { key: 'cust', header: 'Customer', render: (r) => r.customerName },
    { key: 'so', header: 'Sales Order', render: (r) => r.salesOrderNo ?? '—' },
    { key: 'veh', header: 'Vehicle / LR', render: (r) => `${r.vehicleNo ?? '—'} ${r.lrNo ? `/ ${r.lrNo}` : ''}` },
    { key: 'cogs', header: 'COGS (₹)', align: 'right', render: (r) => r.totalCogs },
    { key: 'status', header: 'Status', render: (r) => r.status },
  ];

  const invCols: ColumnDef<SalesInvoiceDto>[] = [
    { key: 'no', header: 'Invoice No', render: (r) => <span className="font-mono text-xs font-medium">{r.invoiceNo}</span> },
    { key: 'date', header: 'Date / Due', render: (r) => `${r.invoiceDate} → ${r.dueDate}` },
    { key: 'cust', header: 'Customer', render: (r) => r.customerName },
    { key: 'gst', header: 'GST (C/S/I)', align: 'right', render: (r) => r.interState ? `IGST ${r.igstAmount}` : `C ${r.cgstAmount} + S ${r.sgstAmount}` },
    { key: 'total', header: 'Total (₹)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.totalAmount}</span> },
    { key: 'due', header: 'Balance (₹)', align: 'right', render: (r) => <span className="font-mono font-semibold">{r.outstandingAmount}</span> },
    { key: 'status', header: 'Status', render: (r) => r.status },
    {
      key: 'pdf', header: 'Tax PDF', align: 'right',
      render: (r) => (
        <button
          type="button"
          onClick={() => downloadAuthorizedFile(`/sales/invoices/${r.id}/pdf`, `${r.invoiceNo}.pdf`).catch((e) => setErrMsg(e.message))}
          className="inline-flex items-center gap-1 rounded border border-[var(--border)] px-2 py-1 text-xs"
        >
          <FileDown className="h-3 w-3" /> PDF
        </button>
      ),
    },
  ];

  const cnCols: ColumnDef<CreditNoteDto>[] = [
    { key: 'no', header: 'Credit Note', render: (r) => <span className="font-mono text-xs font-medium">{r.creditNoteNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.noteDate },
    { key: 'cust', header: 'Customer', render: (r) => r.customerName },
    { key: 'inv', header: 'Invoice', render: (r) => r.invoiceNo ?? '—' },
    { key: 'reason', header: 'Reason', render: (r) => r.reason },
    { key: 'total', header: 'Total (₹)', align: 'right', render: (r) => r.totalAmount },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-lg font-semibold">Sales, FEFO Dispatch &amp; GST Tax Invoicing</h1>
          <p className="text-xs text-[var(--text-muted)]">
            Quotations, credit-controlled Sales Orders, FEFO dispatch from released FG lots, CGST/SGST/IGST Tax Invoices (PDF), and Credit Notes.
          </p>
        </div>
        {canSell && (
          <div className="flex flex-wrap gap-2">
            <button type="button" onClick={() => {
              setErrMsg(null);
              quoteForm.reset({ quoteDate: new Date().toISOString().slice(0, 10), customerId: customers[0]?.id ?? '', skuId: fgSkus[0]?.id ?? '', packs: '100', unitRate: fgSkus[0]?.defaultSellingPrice ?? '46.00', discountPct: '0.000', taxRateId: taxes[1]?.id ?? taxes[0]?.id ?? '' });
              setQuoteOpen(true);
            }} className="inline-flex items-center gap-1 rounded-lg border border-[var(--border)] px-3 py-1.5 text-xs font-medium">
              <Plus className="h-3.5 w-3.5" /> Quote
            </button>
            <button type="button" onClick={() => {
              setErrMsg(null);
              orderForm.reset({ orderDate: new Date().toISOString().slice(0, 10), customerId: customers[0]?.id ?? '', warehouseId: warehouses.find((w) => w.warehouseType === 'FINISHED_GOODS')?.id ?? warehouses[0]?.id ?? '', skuId: fgSkus[0]?.id ?? '', packs: '50', unitRate: fgSkus[0]?.defaultSellingPrice ?? '46.00', discountPct: '0.000', taxRateId: taxes[1]?.id ?? taxes[0]?.id ?? '', remarks: '' });
              setOrderOpen(true);
            }} className="inline-flex items-center gap-1 rounded-lg bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">
              <Plus className="h-3.5 w-3.5" /> Sales Order
            </button>
            <button type="button" onClick={() => {
              setErrMsg(null);
              const openChallan = (challansQuery.data?.content ?? []).find((c) => c.status === 'DISPATCHED');
              invForm.reset({ invoiceDate: new Date().toISOString().slice(0, 10), customerId: openChallan?.customerId ?? customers[0]?.id ?? '', challanId: openChallan?.id ?? '', skuId: fgSkus[0]?.id ?? '', packs: '50', unitRate: fgSkus[0]?.defaultSellingPrice ?? '46.00', taxRateId: taxes[1]?.id ?? taxes[0]?.id ?? '' });
              setInvOpen(true);
            }} className="inline-flex items-center gap-1 rounded-lg border border-[var(--border)] px-3 py-1.5 text-xs font-medium">
              <Plus className="h-3.5 w-3.5" /> GST Invoice
            </button>
            <button type="button" onClick={() => {
              setErrMsg(null);
              cnForm.reset({ noteDate: new Date().toISOString().slice(0, 10), customerId: customers[0]?.id ?? '', salesInvoiceId: invoicesQuery.data?.content[0]?.id ?? '', skuId: fgSkus[0]?.id ?? '', warehouseId: warehouses.find((w) => w.warehouseType === 'FINISHED_GOODS')?.id ?? warehouses[0]?.id ?? '', conditionStatus: 'GOOD', packs: '5', unitRate: fgSkus[0]?.defaultSellingPrice ?? '46.00', reason: 'Return' });
              setCnOpen(true);
            }} className="inline-flex items-center gap-1 rounded-lg border border-[var(--border)] px-3 py-1.5 text-xs font-medium">
              <Plus className="h-3.5 w-3.5" /> Credit Note
            </button>
          </div>
        )}
      </div>

      {errMsg && <p className="rounded-lg bg-[var(--danger)]/10 px-3 py-2 text-sm text-[var(--danger)]">{errMsg}</p>}

      <div className="flex flex-wrap gap-2 border-b border-[var(--border)] pb-2">
        {([
          ['orders', 'Sales Orders'],
          ['challans', 'Delivery Challans (FEFO)'],
          ['invoices', 'GST Tax Invoices'],
          ['quotes', 'Quotations'],
          ['returns', 'Credit Notes & Returns'],
        ] as const).map(([key, label]) => (
          <button key={key} type="button" onClick={() => setTab(key)} className={`rounded-lg px-3 py-1.5 text-sm font-medium ${tab === key ? 'bg-[var(--accent)] text-[var(--accent-fg)]' : 'bg-[var(--surface-muted)] text-[var(--text)]'}`}>
            {label}
          </button>
        ))}
      </div>

      {tab === 'quotes' && <DataTable caption="Sales quotations" columns={quoteCols} rows={quotesQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={quotesQuery.isLoading} />}
      {tab === 'orders' && <DataTable caption="Sales orders" columns={orderCols} rows={ordersQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={ordersQuery.isLoading} />}
      {tab === 'challans' && <DataTable caption="Delivery challans" columns={challanCols} rows={challansQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={challansQuery.isLoading} />}
      {tab === 'invoices' && <DataTable caption="GST sales invoices" columns={invCols} rows={invoicesQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={invoicesQuery.isLoading} />}
      {tab === 'returns' && <DataTable caption="Sales credit notes" columns={cnCols} rows={cnQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={cnQuery.isLoading} />}

      <ModalDialog open={quoteOpen} onClose={() => setQuoteOpen(false)} title="Create Quotation">
        <form onSubmit={quoteForm.handleSubmit((v) => quoteMut.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Date" required>{(id) => <TextInput id={id} type="date" {...quoteForm.register('quoteDate')} />}</FormField>
            <FormField label="Customer" required>{(id) => <SelectInput id={id} {...quoteForm.register('customerId')}>{customers.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</SelectInput>}</FormField>
            <FormField label="SKU" required>{(id) => <SelectInput id={id} {...quoteForm.register('skuId')}>{fgSkus.map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Packs" required>{(id) => <TextInput id={id} type="number" {...quoteForm.register('packs')} />}</FormField>
            <FormField label="Rate / Pack (₹)" required>{(id) => <TextInput id={id} {...quoteForm.register('unitRate')} />}</FormField>
            <FormField label="Tax Rate">{(id) => <SelectInput id={id} {...quoteForm.register('taxRateId')}>{taxes.map((t) => <option key={t.id} value={t.id}>{t.code} ({t.igstPercent}%)</option>)}</SelectInput>}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setQuoteOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-4 py-1.5 text-sm text-[var(--accent-fg)]">Save Quote</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={orderOpen} onClose={() => setOrderOpen(false)} title="New Sales Order">
        <form onSubmit={orderForm.handleSubmit((v) => orderMut.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Order Date" required>{(id) => <TextInput id={id} type="date" {...orderForm.register('orderDate')} />}</FormField>
            <FormField label="Customer" required>{(id) => <SelectInput id={id} {...orderForm.register('customerId')}>{customers.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Dispatch Warehouse" required>{(id) => <SelectInput id={id} {...orderForm.register('warehouseId')}>{warehouses.map((w) => <option key={w.id} value={w.id}>{w.code} — {w.name}</option>)}</SelectInput>}</FormField>
            <FormField label="SKU" required>{(id) => <SelectInput id={id} {...orderForm.register('skuId')}>{fgSkus.map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Packs" required>{(id) => <TextInput id={id} type="number" {...orderForm.register('packs')} />}</FormField>
            <FormField label="Rate / Pack (₹)" required>{(id) => <TextInput id={id} {...orderForm.register('unitRate')} />}</FormField>
            <FormField label="Discount %">{(id) => <TextInput id={id} {...orderForm.register('discountPct')} />}</FormField>
            <FormField label="GST Rate">{(id) => <SelectInput id={id} {...orderForm.register('taxRateId')}>{taxes.map((t) => <option key={t.id} value={t.id}>{t.code} ({t.igstPercent}%)</option>)}</SelectInput>}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setOrderOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-4 py-1.5 text-sm text-[var(--accent-fg)]">Create Order</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(dispatchOrder)} onClose={() => setDispatchOrder(null)} title={`Dispatch FEFO — ${dispatchOrder?.orderNo ?? ''}`}>
        <form onSubmit={dispatchForm.handleSubmit((v) => dispatchMut.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Dispatch Date" required>{(id) => <TextInput id={id} type="date" {...dispatchForm.register('dispatchDate')} />}</FormField>
            <FormField label="Packs to Dispatch" required>{(id) => <TextInput id={id} type="number" {...dispatchForm.register('packs')} />}</FormField>
            <FormField label="Vehicle No">{(id) => <TextInput id={id} {...dispatchForm.register('vehicleNo')} />}</FormField>
            <FormField label="Transporter">{(id) => <TextInput id={id} {...dispatchForm.register('transporterName')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setDispatchOrder(null)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-4 py-1.5 text-sm text-[var(--accent-fg)]">Dispatch Challan</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={invOpen} onClose={() => setInvOpen(false)} title="Post GST Tax Invoice">
        <form onSubmit={invForm.handleSubmit((v) => invMut.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Invoice Date" required>{(id) => <TextInput id={id} type="date" {...invForm.register('invoiceDate')} />}</FormField>
            <FormField label="Customer" required>{(id) => <SelectInput id={id} {...invForm.register('customerId')}>{customers.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</SelectInput>}</FormField>
            <FormField label="From Delivery Challan (optional)">{(id) => (
              <SelectInput id={id} {...invForm.register('challanId')}>
                <option value="">Direct Invoice (Enter SKU)</option>
                {(challansQuery.data?.content ?? []).filter((c) => c.status === 'DISPATCHED').map((c) => <option key={c.id} value={c.id}>{c.challanNo} — {c.customerName}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="SKU (if direct)">{(id) => <SelectInput id={id} {...invForm.register('skuId')}>{fgSkus.map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Packs (if direct)">{(id) => <TextInput id={id} type="number" {...invForm.register('packs')} />}</FormField>
            <FormField label="Rate / Pack (₹)">{(id) => <TextInput id={id} {...invForm.register('unitRate')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setInvOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-4 py-1.5 text-sm text-[var(--accent-fg)]">Post Invoice</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={cnOpen} onClose={() => setCnOpen(false)} title="Issue Sales Credit Note / Return">
        <form onSubmit={cnForm.handleSubmit((v) => cnMut.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Date" required>{(id) => <TextInput id={id} type="date" {...cnForm.register('noteDate')} />}</FormField>
            <FormField label="Customer" required>{(id) => <SelectInput id={id} {...cnForm.register('customerId')}>{customers.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</SelectInput>}</FormField>
            <FormField label="SKU" required>{(id) => <SelectInput id={id} {...cnForm.register('skuId')}>{fgSkus.map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Return Warehouse" required>{(id) => <SelectInput id={id} {...cnForm.register('warehouseId')}>{warehouses.map((w) => <option key={w.id} value={w.id}>{w.code}</option>)}</SelectInput>}</FormField>
            <FormField label="Condition" required>{(id) => <SelectInput id={id} {...cnForm.register('conditionStatus')}><option value="GOOD">GOOD (Restore Sellable FG)</option><option value="DAMAGED">DAMAGED (Quarantine / Block)</option></SelectInput>}</FormField>
            <FormField label="Packs Returned" required>{(id) => <TextInput id={id} type="number" {...cnForm.register('packs')} />}</FormField>
            <FormField label="Credit Rate / Pack (₹)" required>{(id) => <TextInput id={id} {...cnForm.register('unitRate')} />}</FormField>
            <FormField label="Reason" required>{(id) => <TextInput id={id} {...cnForm.register('reason')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setCnOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-4 py-1.5 text-sm text-[var(--accent-fg)]">Post Credit Note</button></div>
        </form>
      </ModalDialog>
    </div>
  );
}
