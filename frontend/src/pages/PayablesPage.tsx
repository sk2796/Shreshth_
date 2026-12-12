import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { FarmerDto, PageResponse, VendorLedgerResponse, VendorPaymentDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

export function PayablesPage() {
  const { hasAnyRole } = useAuth();
  const canPay = hasAnyRole('ADMIN', 'ACCOUNTS');
  const qc = useQueryClient();
  const [selectedVendor, setSelectedVendor] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const vendorsQuery = useQuery({ queryKey: ['farmers-all'], queryFn: () => apiFetch<PageResponse<FarmerDto>>('/masters/farmers?size=100') });
  const paymentsQuery = useQuery({ queryKey: ['vendor-payments'], queryFn: () => apiFetch<PageResponse<VendorPaymentDto>>('/procurement/payments?size=50') });

  useEffect(() => {
    if (!selectedVendor && vendorsQuery.data?.content.length) {
      setSelectedVendor(vendorsQuery.data.content[0].id);
    }
  }, [vendorsQuery.data, selectedVendor]);

  const ledgerQuery = useQuery({
    queryKey: ['vendor-ledger', selectedVendor],
    enabled: Boolean(selectedVendor),
    queryFn: () => apiFetch<VendorLedgerResponse>(`/procurement/vendors/${selectedVendor}/ledger`),
  });

  const payForm = useForm({
    defaultValues: { paymentDate: new Date().toISOString().slice(0, 10), vendorId: '', paymentMode: 'BANK', referenceNo: '', amount: '1000.00', remarks: '' },
  });

  const payMutation = useMutation({
    mutationFn: (v: any) => apiFetch('/procurement/payments', { method: 'POST', body: JSON.stringify({ ...v, allocations: [] }) }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['vendor-payments'] });
      qc.invalidateQueries({ queryKey: ['vendor-ledger'] });
      setModalOpen(false);
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Payment failed'),
  });

  const payCols: ColumnDef<VendorPaymentDto>[] = [
    { key: 'no', header: 'Payment No', render: (r) => <span className="font-mono text-xs font-medium">{r.paymentNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.paymentDate },
    { key: 'vendor', header: 'Vendor', render: (r) => r.vendorName },
    { key: 'mode', header: 'Mode / Ref', render: (r) => `${r.paymentMode}${r.referenceNo ? ` (${r.referenceNo})` : ''}` },
    { key: 'amt', header: 'Amount (₹)', align: 'right', render: (r) => r.amount },
    { key: 'unalloc', header: 'Unallocated (₹)', align: 'right', render: (r) => r.unallocatedAmount },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Payables &amp; Vendor Ledger</h1>
          <p className="text-xs text-[var(--text-muted)]">Supplier payments, invoice allocations, and live payable statements</p>
        </div>
        {canPay && (
          <button type="button" onClick={() => {
            setErrMsg(null);
            payForm.reset({ paymentDate: new Date().toISOString().slice(0, 10), vendorId: selectedVendor || (vendorsQuery.data?.content[0]?.id ?? ''), paymentMode: 'BANK', referenceNo: '', amount: '5000.00', remarks: '' });
            setModalOpen(true);
          }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
            <Plus className="h-4 w-4" aria-hidden="true" /> Record Vendor Payment
          </button>
        )}
      </div>

      <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="text-sm font-semibold">Vendor Statement</h2>
          <SelectInput aria-label="Select vendor" value={selectedVendor} onChange={(e) => setSelectedVendor(e.target.value)} className="max-w-xs">
            {(vendorsQuery.data?.content ?? []).map((v) => <option key={v.id} value={v.id}>{v.code} — {v.name}</option>)}
          </SelectInput>
        </div>

        {ledgerQuery.data && (
          <>
            <div className="grid gap-3 sm:grid-cols-4 text-xs">
              <div className="rounded-lg bg-[var(--surface-muted)] p-3"><div className="text-[var(--text-muted)]">Opening</div><div className="mt-1 text-base font-semibold tabular-nums">₹{ledgerQuery.data.openingBalance}</div></div>
              <div className="rounded-lg bg-[var(--surface-muted)] p-3"><div className="text-[var(--text-muted)]">Billed</div><div className="mt-1 text-base font-semibold tabular-nums">₹{ledgerQuery.data.totalBilled}</div></div>
              <div className="rounded-lg bg-[var(--surface-muted)] p-3"><div className="text-[var(--text-muted)]">Paid</div><div className="mt-1 text-base font-semibold tabular-nums">₹{ledgerQuery.data.totalPaid}</div></div>
              <div className="rounded-lg bg-[var(--surface-muted)] p-3"><div className="text-[var(--text-muted)]">Current Payable</div><div className="mt-1 text-base font-semibold tabular-nums text-[var(--accent)]">₹{ledgerQuery.data.currentPayable}</div></div>
            </div>
            <DataTable
              caption="Vendor ledger entries"
              rows={ledgerQuery.data.entries}
              rowKey={(r) => `${r.documentNo}-${r.date}`}
              columns={[
                { key: 'date', header: 'Date', render: (r) => r.date },
                { key: 'doc', header: 'Document', render: (r) => <span className="font-mono text-xs">{r.documentNo}</span> },
                { key: 'type', header: 'Type', render: (r) => r.type },
                { key: 'cr', header: 'Billed (Cr ₹)', align: 'right', render: (r) => r.creditAmount },
                { key: 'dr', header: 'Paid/Ret (Dr ₹)', align: 'right', render: (r) => r.debitAmount },
                { key: 'bal', header: 'Balance (₹)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.runningBalance}</span> },
              ]}
            />
          </>
        )}
      </section>

      <section className="space-y-2">
        <h2 className="text-sm font-semibold">Recent Vendor Payments</h2>
        <DataTable caption="Vendor payments" rows={paymentsQuery.data?.content ?? []} columns={payCols} rowKey={(r) => r.id} isLoading={paymentsQuery.isLoading} />
      </section>

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title="Record Vendor Payment">
        <form onSubmit={payForm.handleSubmit((v) => payMutation.mutate(v))} className="space-y-3">
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <FormField label="Date" required>{(id) => <TextInput id={id} type="date" {...payForm.register('paymentDate')} />}</FormField>
          <FormField label="Vendor" required>{(id) => <SelectInput id={id} {...payForm.register('vendorId')}>{(vendorsQuery.data?.content ?? []).map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}</SelectInput>}</FormField>
          <FormField label="Mode" required>{(id) => <SelectInput id={id} {...payForm.register('paymentMode')}><option value="BANK">BANK</option><option value="CASH">CASH</option><option value="UPI">UPI</option><option value="CHEQUE">CHEQUE</option></SelectInput>}</FormField>
          <FormField label="Reference / UTR">{(id) => <TextInput id={id} {...payForm.register('referenceNo')} />}</FormField>
          <FormField label="Amount (₹)" required>{(id) => <TextInput id={id} {...payForm.register('amount')} />}</FormField>
          <FormField label="Remarks">{(id) => <TextInput id={id} {...payForm.register('remarks')} />}</FormField>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setModalOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Post Payment</button></div>
        </form>
      </ModalDialog>
    </div>
  );
}
