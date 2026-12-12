import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { PageResponse, UnitDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, TextInput } from '../components/FormControls';

const schema = z.object({
  code: z.string().min(1).max(20),
  name: z.string().min(1).max(80),
  conversionToKg: z.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  active: z.boolean(),
});

type FormValues = z.infer<typeof schema>;

export function UnitsPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'PRODUCTION', 'PURCHASE');
  const qc = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<UnitDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['units'],
    queryFn: () => apiFetch<PageResponse<UnitDto>>('/masters/units?size=50'),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<FormValues>({ resolver: zodResolver(schema) });

  const saveMutation = useMutation({
    mutationFn: (v: FormValues) =>
      editing
        ? apiFetch<UnitDto>(`/masters/units/${editing.id}`, { method: 'PUT', body: JSON.stringify(v) })
        : apiFetch<UnitDto>('/masters/units', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['units'] }); setModalOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Save failed'),
  });

  const columns: ColumnDef<UnitDto>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'Unit Name', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'conv', header: 'Kg Equivalent', align: 'right', render: (r) => r.conversionToKg },
    ...(canEdit
      ? [{
          key: 'actions', header: 'Actions', align: 'right' as const,
          render: (r: UnitDto) => (
            <button type="button" onClick={() => { setEditing(r); setErrMsg(null); reset({ code: r.code, name: r.name, conversionToKg: r.conversionToKg, active: r.active }); setModalOpen(true); }} className="rounded border border-[var(--border)] px-2.5 py-1 text-xs">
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
          <h1 className="text-xl font-semibold">Units of Measure</h1>
          <p className="text-xs text-[var(--text-muted)]">Weight conversions (50 kg bag, 5 kg pack, 10 kg pack, quintal)</p>
        </div>
        {canEdit && (
          <button type="button" onClick={() => { setEditing(null); setErrMsg(null); reset({ code: '', name: '', conversionToKg: '1.000', active: true }); setModalOpen(true); }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
            <Plus className="h-4 w-4" aria-hidden="true" /> Add Unit
          </button>
        )}
      </div>

      <DataTable caption="Units list" rows={query.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={query.isLoading} />

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Edit Unit' : 'New Unit'}>
        <form onSubmit={handleSubmit((v) => saveMutation.mutate(v))} className="space-y-3" noValidate>
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <FormField label="Code" required error={errors.code?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('code')} />}</FormField>
          <FormField label="Name" required error={errors.name?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('name')} />}</FormField>
          <FormField label="Conversion to kg" required error={errors.conversionToKg?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('conversionToKg')} />}</FormField>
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
