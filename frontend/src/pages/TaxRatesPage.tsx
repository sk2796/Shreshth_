import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { PageResponse, TaxRateDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, TextInput } from '../components/FormControls';

const schema = z.object({
  code: z.string().min(1).max(30),
  name: z.string().min(1).max(120),
  hsnCode: z.string().min(2).max(12),
  cgstPercent: z.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  sgstPercent: z.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  igstPercent: z.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  active: z.boolean(),
});

type FormValues = z.infer<typeof schema>;

export function TaxRatesPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'ACCOUNTS');
  const qc = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<TaxRateDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['tax-rates'],
    queryFn: () => apiFetch<PageResponse<TaxRateDto>>('/masters/tax-rates?size=50'),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<FormValues>({ resolver: zodResolver(schema) });

  const saveMutation = useMutation({
    mutationFn: (v: FormValues) =>
      editing
        ? apiFetch<TaxRateDto>(`/masters/tax-rates/${editing.id}`, { method: 'PUT', body: JSON.stringify(v) })
        : apiFetch<TaxRateDto>('/masters/tax-rates', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['tax-rates'] }); setModalOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Save failed'),
  });

  const columns: ColumnDef<TaxRateDto>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'Slab Name', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'hsn', header: 'HSN', render: (r) => r.hsnCode },
    { key: 'cgst', header: 'CGST %', align: 'right', render: (r) => r.cgstPercent },
    { key: 'sgst', header: 'SGST %', align: 'right', render: (r) => r.sgstPercent },
    { key: 'igst', header: 'IGST %', align: 'right', render: (r) => r.igstPercent },
    ...(canEdit
      ? [{
          key: 'actions', header: 'Actions', align: 'right' as const,
          render: (r: TaxRateDto) => (
            <button type="button" onClick={() => { setEditing(r); setErrMsg(null); reset({ code: r.code, name: r.name, hsnCode: r.hsnCode, cgstPercent: r.cgstPercent, sgstPercent: r.sgstPercent, igstPercent: r.igstPercent, active: r.active }); setModalOpen(true); }} className="rounded border border-[var(--border)] px-2.5 py-1 text-xs">
              Edit
            </button>
          ),
        }]
      : []),
  ];

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-semibold">GST Tax Rates</h1>
          <p className="text-xs text-[var(--text-muted)]">Indian GST HSN slabs (CGST + SGST = IGST)</p>
        </div>
        {canEdit && (
          <button type="button" onClick={() => { setEditing(null); setErrMsg(null); reset({ code: '', name: '', hsnCode: '1101', cgstPercent: '2.500', sgstPercent: '2.500', igstPercent: '5.000', active: true }); setModalOpen(true); }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
            <Plus className="h-4 w-4" aria-hidden="true" /> Add Tax Slab
          </button>
        )}
      </div>

      <DataTable caption="GST tax rates list" rows={query.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={query.isLoading} />

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Edit GST Slab' : 'New GST Slab'}>
        <form onSubmit={handleSubmit((v) => saveMutation.mutate(v))} className="space-y-3" noValidate>
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Code" required error={errors.code?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('code')} />}</FormField>
            <FormField label="HSN Code" required error={errors.hsnCode?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('hsnCode')} />}</FormField>
            <FormField label="Name" required error={errors.name?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('name')} />}</FormField>
            <FormField label="CGST %" required error={errors.cgstPercent?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('cgstPercent')} />}</FormField>
            <FormField label="SGST %" required error={errors.sgstPercent?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('sgstPercent')} />}</FormField>
            <FormField label="IGST %" required error={errors.igstPercent?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('igstPercent')} />}</FormField>
          </div>
          <label className="flex items-center gap-2 text-xs font-medium"><input type="checkbox" {...register('active')} /> Active</label>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setModalOpen(false)} className="rounded-md border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button>
            <button type="submit" className="rounded-md bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Save</button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
