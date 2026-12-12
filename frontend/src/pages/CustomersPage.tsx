import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Search } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { CustomerDto, PageResponse } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, TextInput } from '../components/FormControls';

const customerSchema = z.object({
  code: z.string().min(1).max(30),
  name: z.string().min(1).max(180),
  tradeName: z.string().max(180).optional(),
  gstin: z.string().regex(/^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/, 'Invalid GSTIN format').optional(),
  stateCode: z.string().regex(/^$|^[0-9]{2}$/, '2-digit state code').optional(),
  phone: z.string().regex(/^$|^[0-9]{10}$/, 'Mobile number must be exactly 10 digits').optional(),
  email: z.string().email('Invalid email').or(z.literal('')).optional(),
  billingAddress: z.string().max(400).optional(),
  creditLimit: z.string().regex(/^\d+(\.\d{1,2})?$/, 'Use up to 2 decimals'),
  paymentTermsDays: z.coerce.number().int().min(0),
  openingBalance: z.string().regex(/^-?\d+(\.\d{1,2})?$/, 'Use up to 2 decimals'),
  active: z.boolean(),
});

type CustomerForm = z.infer<typeof customerSchema>;

export function CustomersPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'SALES', 'ACCOUNTS');
  const qc = useQueryClient();
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<CustomerDto | null>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['customers', search, page],
    queryFn: () =>
      apiFetch<PageResponse<CustomerDto>>(
        `/masters/customers?page=${page}&size=15&search=${encodeURIComponent(search)}`
      ),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<CustomerForm>({
    resolver: zodResolver(customerSchema),
    defaultValues: {
      code: '', name: '', gstin: '', stateCode: '23', creditLimit: '0.00',
      paymentTermsDays: 15, openingBalance: '0.00', active: true,
    },
  });

  const saveMutation = useMutation({
    mutationFn: (values: CustomerForm) => {
      const payload = { ...values, shippingAddress: values.billingAddress };
      return editing
        ? apiFetch<CustomerDto>(`/masters/customers/${editing.id}`, { method: 'PUT', body: JSON.stringify(payload) })
        : apiFetch<CustomerDto>('/masters/customers', { method: 'POST', body: JSON.stringify(payload) });
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['customers'] });
      setModalOpen(false);
    },
    onError: (err) => setFormError(err instanceof ApiError ? err.message : 'Failed to save customer'),
  });

  const openCreate = () => {
    setEditing(null);
    setFormError(null);
    reset({
      code: '', name: '', tradeName: '', gstin: '', stateCode: '23', phone: '',
      email: '', billingAddress: '', creditLimit: '100000.00', paymentTermsDays: 15,
      openingBalance: '0.00', active: true,
    });
    setModalOpen(true);
  };

  const openEdit = (c: CustomerDto) => {
    setEditing(c);
    setFormError(null);
    reset({
      code: c.code, name: c.name, tradeName: c.tradeName ?? '', gstin: c.gstin ?? '',
      stateCode: c.stateCode ?? '', phone: c.phone ?? '', email: c.email ?? '',
      billingAddress: c.billingAddress ?? '', creditLimit: c.creditLimit,
      paymentTermsDays: c.paymentTermsDays, openingBalance: c.openingBalance, active: c.active,
    });
    setModalOpen(true);
  };

  const columns: ColumnDef<CustomerDto>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'Customer Name', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'gstin', header: 'GSTIN', render: (r) => r.gstin || 'Unregistered' },
    { key: 'state', header: 'State', render: (r) => r.stateCode || '—' },
    { key: 'credit', header: 'Credit Limit (₹)', align: 'right', render: (r) => r.creditLimit },
    { key: 'terms', header: 'Terms', align: 'right', render: (r) => `${r.paymentTermsDays}d` },
    ...(canEdit
      ? [{
          key: 'actions',
          header: 'Actions',
          align: 'right' as const,
          render: (r: CustomerDto) => (
            <button type="button" onClick={() => openEdit(r)} className="rounded border border-[var(--border)] px-2.5 py-1 text-xs font-medium hover:bg-[var(--surface-muted)]">
              Edit
            </button>
          ),
        }]
      : []),
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Customers</h1>
          <p className="text-xs text-[var(--text-muted)]">Distributors &amp; B2B buyers with GSTIN and credit terms</p>
        </div>
        {canEdit && (
          <button type="button" onClick={openCreate} className="inline-flex items-center gap-1.5 rounded-md bg-[var(--accent)] px-3.5 py-2 text-xs font-medium text-[var(--accent-fg)]">
            <Plus className="h-4 w-4" aria-hidden="true" />
            Add Customer
          </button>
        )}
      </div>

      <div className="relative max-w-sm">
        <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-[var(--text-muted)]" aria-hidden="true" />
        <TextInput type="search" aria-label="Search customers" placeholder="Search code, name, GSTIN..." value={search} onChange={(e) => { setSearch(e.target.value); setPage(0); }} className="pl-9" />
      </div>

      <DataTable caption="Customers directory" rows={query.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={query.isLoading} page={query.data?.page ?? 0} totalPages={query.data?.totalPages ?? 1} totalElements={query.data?.totalElements} onPageChange={setPage} />

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Edit Customer' : 'New Customer'}>
        <form onSubmit={handleSubmit((v) => saveMutation.mutate(v))} className="space-y-3" noValidate>
          {formError && <div role="alert" className="rounded-md border border-[var(--danger)]/40 bg-[var(--danger)]/10 px-3 py-2 text-xs text-[var(--danger)]">{formError}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Code" required error={errors.code?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('code')} />}</FormField>
            <FormField label="Legal Name" required error={errors.name?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('name')} />}</FormField>
            <FormField label="GSTIN" error={errors.gstin?.message} hint="15-char GSTIN or blank">{(id, db) => <TextInput id={id} aria-describedby={db} {...register('gstin')} />}</FormField>
            <FormField label="State Code" error={errors.stateCode?.message} hint="2 digits e.g. 23">{(id, db) => <TextInput id={id} aria-describedby={db} {...register('stateCode')} />}</FormField>
            <FormField label="Phone" error={errors.phone?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('phone')} />}</FormField>
            <FormField label="Email" error={errors.email?.message}>{(id, db) => <TextInput id={id} type="email" aria-describedby={db} {...register('email')} />}</FormField>
            <FormField label="Credit Limit (₹)" required error={errors.creditLimit?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('creditLimit')} />}</FormField>
            <FormField label="Payment Terms (Days)" required error={errors.paymentTermsDays?.message}>{(id, db) => <TextInput id={id} type="number" aria-describedby={db} {...register('paymentTermsDays')} />}</FormField>
            <FormField label="Opening Balance (₹)" required error={errors.openingBalance?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('openingBalance')} />}</FormField>
          </div>
          <label className="flex items-center gap-2 text-xs font-medium"><input type="checkbox" {...register('active')} /> Active customer</label>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalOpen(false)} className="rounded-md border border-[var(--border)] px-3.5 py-2 text-xs font-medium">Cancel</button>
            <button type="submit" disabled={saveMutation.isPending} className="rounded-md bg-[var(--accent)] px-3.5 py-2 text-xs font-medium text-[var(--accent-fg)]">Save Customer</button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
