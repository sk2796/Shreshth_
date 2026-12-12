import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type {
  AgeingBucketRow,
  CustomerDto,
  CustomerLedgerDto,
  CustomerReceiptDto,
  PageResponse,
} from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function ReceivablesPage() {
  const { hasAnyRole } = useAuth();
  const canCollect = hasAnyRole('ADMIN', 'ACCOUNTS', 'SALES');
  const qc = useQueryClient();
  const [tab, setTab] = useState<'receipts' | 'ageing' | 'ledger'>('receipts');
  const [selectedCustomerId, setSelectedCustomerId] = useState('');
  const [recOpen, setRecOpen] = useState(false);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const receiptsQuery = useQuery({ queryKey: ['cust-receipts'], queryFn: () => apiFetch<PageResponse<CustomerReceiptDto>>('/sales/receipts?size=50') });
  const ageingQuery = useQuery({ queryKey: ['ar-ageing'], queryFn: () => apiFetch<AgeingBucketRow[]>('/sales/receivables/ageing') });
  const customersQuery = useQuery({ queryKey: ['cust-all'], queryFn: () => apiFetch<PageResponse<CustomerDto>>('/masters/customers?size=100') });

  const activeCustomerId = selectedCustomerId || customersQuery.data?.content[0]?.id || '';
  const ledgerQuery = useQuery({
    queryKey: ['cust-ledger', activeCustomerId],
    queryFn: () => apiFetch<CustomerLedgerDto>(`/sales/customers/${activeCustomerId}/ledger`),
    enabled: Boolean(activeCustomerId),
  });

  const recForm = useForm({
    defaultValues: { receiptDate: new Date().toISOString().slice(0, 10), customerId: '', paymentMode: 'BANK', referenceNo: '', amount: '1000.00', autoAllocateFifo: true, remarks: '' },
  });

  const recMut = useMutation({
    mutationFn: (v: any) => apiFetch('/sales/receipts', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['cust-receipts'] });
      qc.invalidateQueries({ queryKey: ['ar-ageing'] });
      qc.invalidateQueries({ queryKey: ['cust-ledger'] });
      qc.invalidateQueries({ queryKey: ['sales-invoices'] });
      setRecOpen(false);
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Receipt failed'),
  });

  const receiptCols: ColumnDef<CustomerReceiptDto>[] = [
    { key: 'no', header: 'Receipt No', render: (r) => <span className="font-mono text-xs font-medium">{r.receiptNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.receiptDate },
    { key: 'cust', header: 'Customer', render: (r) => r.customerName },
    { key: 'mode', header: 'Mode / Ref', render: (r) => `${r.paymentMode}${r.referenceNo ? ` (${r.referenceNo})` : ''}` },
    { key: 'amt', header: 'Amount (₹)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.amount}</span> },
    { key: 'unalloc', header: 'Unallocated (₹)', align: 'right', render: (r) => r.unallocatedAmount },
  ];

  const ageingCols: ColumnDef<AgeingBucketRow>[] = [
    { key: 'cust', header: 'Customer', render: (r) => `${r.customerCode} — ${r.customerName}` },
    { key: 'cur', header: 'Not Due (₹)', align: 'right', render: (r) => r.currentNotDue },
    { key: 'd30', header: '1–30d (₹)', align: 'right', render: (r) => r.days1To30 },
    { key: 'd60', header: '31–60d (₹)', align: 'right', render: (r) => r.days31To60 },
    { key: 'd90', header: '61–90d (₹)', align: 'right', render: (r) => r.days61To90 },
    { key: 'd90p', header: '90+d (₹)', align: 'right', render: (r) => <span className="text-[var(--danger)]">{r.daysOver90}</span> },
    { key: 'tot', header: 'Total Due (₹)', align: 'right', render: (r) => <span className="font-mono font-semibold">{r.totalOutstanding}</span> },
  ];

  const ledgerCols: ColumnDef<CustomerLedgerDto['entries'][number]>[] = [
    { key: 'date', header: 'Date', render: (r) => r.date },
    { key: 'type', header: 'Type', render: (r) => r.docType },
    { key: 'doc', header: 'Doc No', render: (r) => <span className="font-mono text-xs">{r.docNo}</span> },
    { key: 'desc', header: 'Details', render: (r) => r.description },
    { key: 'dr', header: 'Debit (₹)', align: 'right', render: (r) => r.debit },
    { key: 'cr', header: 'Credit (₹)', align: 'right', render: (r) => r.credit },
    { key: 'bal', header: 'Balance (₹)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.balance}</span> },
  ];

  const customers = customersQuery.data?.content ?? [];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-lg font-semibold">Customer Receivables &amp; Ageing</h1>
          <p className="text-xs text-[var(--text-muted)]">
            Record customer collections, auto-allocate FIFO against GST invoices, inspect customer ledgers, and track overdue ageing buckets.
          </p>
        </div>
        {canCollect && (
          <button
            type="button"
            onClick={() => {
              setErrMsg(null);
              recForm.reset({ receiptDate: new Date().toISOString().slice(0, 10), customerId: activeCustomerId, paymentMode: 'BANK', referenceNo: '', amount: '1000.00', autoAllocateFifo: true, remarks: '' });
              setRecOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--accent)] px-3 py-1.5 text-sm font-medium text-[var(--accent-fg)]"
          >
            <Plus className="h-4 w-4" aria-hidden="true" /> Record Collection
          </button>
        )}
      </div>

      {errMsg && <p className="rounded-lg bg-[var(--danger)]/10 px-3 py-2 text-sm text-[var(--danger)]">{errMsg}</p>}

      <div className="flex flex-wrap gap-2 border-b border-[var(--border)] pb-2">
        {([
          ['receipts', 'Collections & Receipts'],
          ['ageing', 'Receivables Ageing'],
          ['ledger', 'Customer Ledger'],
        ] as const).map(([key, label]) => (
          <button key={key} type="button" onClick={() => setTab(key)} className={`rounded-lg px-3 py-1.5 text-sm font-medium ${tab === key ? 'bg-[var(--accent)] text-[var(--accent-fg)]' : 'bg-[var(--surface-muted)] text-[var(--text)]'}`}>
            {label}
          </button>
        ))}
      </div>

      {tab === 'receipts' && <DataTable caption="Customer receipts" columns={receiptCols} rows={receiptsQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={receiptsQuery.isLoading} />}
      {tab === 'ageing' && <DataTable caption="Receivables ageing buckets" columns={ageingCols} rows={ageingQuery.data ?? []} rowKey={(r) => r.customerId} isLoading={ageingQuery.isLoading} />}
      {tab === 'ledger' && (
        <div className="space-y-3">
          <div className="flex flex-wrap items-center gap-3">
            <SelectInput value={activeCustomerId} onChange={(e) => setSelectedCustomerId(e.target.value)} className="max-w-xs">
              {customers.map((c) => <option key={c.id} value={c.id}>{c.code} — {c.name}</option>)}
            </SelectInput>
            {ledgerQuery.data && (
              <div className="text-xs text-[var(--text-muted)]">
                Credit Limit: <strong>₹{ledgerQuery.data.creditLimit}</strong> · Outstanding: <strong className="text-[var(--text)]">₹{ledgerQuery.data.currentOutstanding}</strong>
              </div>
            )}
          </div>
          <DataTable caption="Customer ledger entries" columns={ledgerCols} rows={ledgerQuery.data?.entries ?? []} rowKey={(r, ) => `${r.date}-${r.docNo}-${r.debit}-${r.credit}`} isLoading={ledgerQuery.isLoading} />
        </div>
      )}

      <ModalDialog open={recOpen} onClose={() => setRecOpen(false)} title="Record Customer Collection">
        <form onSubmit={recForm.handleSubmit((v) => recMut.mutate(v))} className="space-y-3">
          {errMsg && <p className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</p>}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Receipt Date" required>{(id) => <TextInput id={id} type="date" {...recForm.register('receiptDate')} />}</FormField>
            <FormField label="Customer" required>{(id) => <SelectInput id={id} {...recForm.register('customerId')}>{customers.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</SelectInput>}</FormField>
            <FormField label="Payment Mode" required>{(id) => <SelectInput id={id} {...recForm.register('paymentMode')}><option value="BANK">BANK (UPI / NEFT / RTGS)</option><option value="CASH">CASH</option><option value="CHEQUE">CHEQUE</option></SelectInput>}</FormField>
            <FormField label="Amount (₹)" required>{(id) => <TextInput id={id} {...recForm.register('amount')} />}</FormField>
            <FormField label="UTR / Reference No">{(id) => <TextInput id={id} {...recForm.register('referenceNo')} />}</FormField>
            <FormField label="Remarks">{(id) => <TextInput id={id} {...recForm.register('remarks')} />}</FormField>
          </div>
          <label className="flex items-center gap-2 text-xs">
            <input type="checkbox" {...recForm.register('autoAllocateFifo')} />
            Auto-allocate FIFO to oldest unpaid GST invoices
          </label>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setRecOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" disabled={recMut.isPending} className="rounded bg-[var(--accent)] px-4 py-1.5 text-sm text-[var(--accent-fg)]">Post Receipt</button></div>
        </form>
      </ModalDialog>
    </div>
  );
}
