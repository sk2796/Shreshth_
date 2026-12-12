import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useFieldArray, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Trash2 } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { PageResponse, PriceListDto, SkuDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

const schema = z.object({
  code: z.string().min(1).max(40),
  name: z.string().min(1).max(160),
  effectiveFrom: z.string().min(1),
  effectiveTo: z.string().optional(),
  isDefault: z.boolean(),
  active: z.boolean(),
  items: z.array(
    z.object({
      skuId: z.string().uuid('Select SKU'),
      unitPrice: z.string().regex(/^\d+(\.\d{1,2})?$/, '2 decimals'),
      minOrderQty: z.string().regex(/^\d+(\.\d{1,3})?$/, '3 decimals'),
    })
  ),
});

type FormValues = z.infer<typeof schema>;

export function PriceListsPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'SALES', 'ACCOUNTS');
  const qc = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<PriceListDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['price-lists'],
    queryFn: () => apiFetch<PageResponse<PriceListDto>>('/masters/price-lists?size=50'),
  });
  const skusQuery = useQuery({
    queryKey: ['skus'],
    queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100'),
  });

  const { register, control, handleSubmit, reset, formState: { errors } } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { code: '', name: '', effectiveFrom: '2026-01-01', isDefault: false, active: true, items: [] },
  });
  const { fields, append, remove } = useFieldArray({ control, name: 'items' });

  const saveMutation = useMutation({
    mutationFn: (v: FormValues) => {
      const payload = { ...v, effectiveTo: v.effectiveTo ? v.effectiveTo : null };
      return editing
        ? apiFetch<PriceListDto>(`/masters/price-lists/${editing.id}`, { method: 'PUT', body: JSON.stringify(payload) })
        : apiFetch<PriceListDto>('/masters/price-lists', { method: 'POST', body: JSON.stringify(payload) });
    },
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['price-lists'] }); setModalOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Save failed'),
  });

  const columns: ColumnDef<PriceListDto>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'Price List', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'eff', header: 'Effective', render: (r) => `${r.effectiveFrom}${r.effectiveTo ? ` → ${r.effectiveTo}` : ' onwards'}` },
    { key: 'count', header: 'SKU Rates', align: 'right', render: (r) => r.items.length },
    { key: 'def', header: 'Default', render: (r) => (r.isDefault ? 'Yes' : 'No') },
    ...(canEdit
      ? [{
          key: 'actions', header: 'Actions', align: 'right' as const,
          render: (r: PriceListDto) => (
            <button type="button" onClick={() => {
              setEditing(r); setErrMsg(null);
              reset({
                code: r.code, name: r.name, effectiveFrom: r.effectiveFrom, effectiveTo: r.effectiveTo ?? '',
                isDefault: r.isDefault, active: r.active,
                items: r.items.map((it) => ({ skuId: it.skuId, unitPrice: it.unitPrice, minOrderQty: it.minOrderQty })),
              });
              setModalOpen(true);
            }} className="rounded border border-[var(--border)] px-2.5 py-1 text-xs">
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
          <h1 className="text-xl font-semibold">Price Lists</h1>
          <p className="text-xs text-[var(--text-muted)]">Wholesale and distributor rate cards by SKU</p>
        </div>
        {canEdit && (
          <button type="button" onClick={() => {
            setEditing(null); setErrMsg(null);
            reset({ code: '', name: '', effectiveFrom: '2026-01-01', effectiveTo: '', isDefault: false, active: true, items: [] });
            setModalOpen(true);
          }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
            <Plus className="h-4 w-4" aria-hidden="true" /> New Price List
          </button>
        )}
      </div>

      <DataTable caption="Price lists" rows={query.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={query.isLoading} />

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Edit Price List' : 'New Price List'}>
        <form onSubmit={handleSubmit((v) => saveMutation.mutate(v))} className="space-y-3" noValidate>
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Code" required error={errors.code?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('code')} />}</FormField>
            <FormField label="Name" required error={errors.name?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('name')} />}</FormField>
            <FormField label="Effective From" required error={errors.effectiveFrom?.message}>{(id, db) => <TextInput id={id} type="date" aria-describedby={db} {...register('effectiveFrom')} />}</FormField>
            <FormField label="Effective To" error={errors.effectiveTo?.message}>{(id, db) => <TextInput id={id} type="date" aria-describedby={db} {...register('effectiveTo')} />}</FormField>
          </div>
          <div className="flex gap-4 text-xs font-medium">
            <label className="flex items-center gap-2"><input type="checkbox" {...register('isDefault')} /> Default price list</label>
            <label className="flex items-center gap-2"><input type="checkbox" {...register('active')} /> Active</label>
          </div>

          <div className="space-y-2 border-t border-[var(--border)] pt-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold">SKU Items</span>
              <button
                type="button"
                onClick={() => append({ skuId: skusQuery.data?.content[0]?.id ?? '', unitPrice: '0.00', minOrderQty: '1.000' })}
                className="rounded border border-[var(--border)] px-2 py-1 text-xs"
              >
                + Add SKU Row
              </button>
            </div>
            {fields.map((field, idx) => (
              <div key={field.id} className="grid grid-cols-12 items-end gap-2">
                <div className="col-span-5">
                  <SelectInput aria-label="SKU" {...register(`items.${idx}.skuId`)}>
                    {(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}
                  </SelectInput>
                </div>
                <div className="col-span-3">
                  <TextInput aria-label="Unit price" placeholder="Price" {...register(`items.${idx}.unitPrice`)} />
                </div>
                <div className="col-span-3">
                  <TextInput aria-label="Min order qty" placeholder="Min Qty" {...register(`items.${idx}.minOrderQty`)} />
                </div>
                <div className="col-span-1">
                  <button type="button" aria-label="Remove item" onClick={() => remove(idx)} className="inline-flex h-9 w-9 items-center justify-center rounded border border-[var(--border)] text-[var(--danger)]">
                    <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                </div>
              </div>
            ))}
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalOpen(false)} className="rounded-md border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button>
            <button type="submit" className="rounded-md bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Save Price List</button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
