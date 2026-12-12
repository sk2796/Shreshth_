import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { PageResponse, WarehouseDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

const schema = z.object({
  code: z.string().min(1).max(30),
  name: z.string().min(1).max(140),
  warehouseType: z.enum(['RAW_GRAIN', 'PACKAGING_STORE', 'BULK_FLOUR', 'FINISHED_GOODS', 'BYPRODUCT', 'VIRTUAL_JOB_WORKER']),
  address: z.string().max(300).optional(),
  capacityKg: z.string().regex(/^$|^\d+(\.\d{1,3})?$/, 'Up to 3 decimals').optional(),
  active: z.boolean(),
});

type FormValues = z.infer<typeof schema>;

export function WarehousesPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'PRODUCTION', 'PURCHASE');
  const qc = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<WarehouseDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['warehouses'],
    queryFn: () => apiFetch<PageResponse<WarehouseDto>>('/masters/warehouses?size=50'),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<FormValues>({ resolver: zodResolver(schema) });

  const saveMutation = useMutation({
    mutationFn: (v: FormValues) => {
      const payload = { ...v, capacityKg: v.capacityKg ? v.capacityKg : null };
      return editing
        ? apiFetch<WarehouseDto>(`/masters/warehouses/${editing.id}`, { method: 'PUT', body: JSON.stringify(payload) })
        : apiFetch<WarehouseDto>('/masters/warehouses', { method: 'POST', body: JSON.stringify(payload) });
    },
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['warehouses'] }); setModalOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Save failed'),
  });

  const columns: ColumnDef<WarehouseDto>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'Name', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'type', header: 'Type', render: (r) => r.warehouseType },
    { key: 'cap', header: 'Capacity (kg)', align: 'right', render: (r) => r.capacityKg ?? '—' },
    { key: 'addr', header: 'Address', render: (r) => r.address || '—' },
    ...(canEdit
      ? [{
          key: 'actions', header: 'Actions', align: 'right' as const,
          render: (r: WarehouseDto) => (
            <button type="button" onClick={() => { setEditing(r); setErrMsg(null); reset({ code: r.code, name: r.name, warehouseType: r.warehouseType, address: r.address ?? '', capacityKg: r.capacityKg ?? '', active: r.active }); setModalOpen(true); }} className="rounded border border-[var(--border)] px-2.5 py-1 text-xs">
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
          <h1 className="text-xl font-semibold">Warehouses &amp; Silos</h1>
          <p className="text-xs text-[var(--text-muted)]">Raw grain godowns, bulk hoppers, and finished pack stores</p>
        </div>
        {canEdit && (
          <button type="button" onClick={() => { setEditing(null); setErrMsg(null); reset({ code: '', name: '', warehouseType: 'FINISHED_GOODS', address: '', capacityKg: '100000.000', active: true }); setModalOpen(true); }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
            <Plus className="h-4 w-4" aria-hidden="true" /> Add Warehouse
          </button>
        )}
      </div>

      <DataTable caption="Warehouses list" rows={query.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={query.isLoading} />

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Edit Warehouse' : 'New Warehouse'}>
        <form onSubmit={handleSubmit((v) => saveMutation.mutate(v))} className="space-y-3" noValidate>
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Code" required error={errors.code?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('code')} />}</FormField>
            <FormField label="Name" required error={errors.name?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('name')} />}</FormField>
            <FormField label="Type" required error={errors.warehouseType?.message}>
              {(id, db) => (
                <SelectInput id={id} aria-describedby={db} {...register('warehouseType')}>
                  <option value="RAW_GRAIN">RAW_GRAIN</option>
                  <option value="PACKAGING_STORE">PACKAGING_STORE</option>
                  <option value="BULK_FLOUR">BULK_FLOUR</option>
                  <option value="FINISHED_GOODS">FINISHED_GOODS</option>
                  <option value="BYPRODUCT">BYPRODUCT</option>
                  <option value="VIRTUAL_JOB_WORKER">VIRTUAL_JOB_WORKER</option>
                </SelectInput>
              )}
            </FormField>
            <FormField label="Capacity (kg)" error={errors.capacityKg?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('capacityKg')} />}</FormField>
          </div>
          <FormField label="Address" error={errors.address?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('address')} />}</FormField>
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
