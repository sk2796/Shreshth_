import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useFieldArray, useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Trash2 } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { BomDto, PageResponse, SkuDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput, ToggleSwitch } from '../components/FormControls';

const schema = z.object({
  code: z.string().min(1).max(40),
  name: z.string().min(1).max(160),
  bomType: z.enum(['PRODUCTION', 'PACKAGING']),
  outputSkuId: z.string().uuid('Select output SKU'),
  outputQty: z.coerce.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  expectedYieldPercent: z.coerce.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  versionNo: z.coerce.number().int().min(1),
  active: z.boolean(),
  components: z.array(z.object({
    componentSkuId: z.string().uuid('Select SKU'),
    qtyPerBatch: z.coerce.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
    isPackaging: z.boolean(),
    notes: z.string().max(250).optional(),
  })).min(1),
});

type FormValues = z.infer<typeof schema>;

export function BomsPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'PRODUCTION', 'PACKAGING');
  const qc = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['boms'],
    queryFn: () => apiFetch<PageResponse<BomDto>>('/masters/boms?size=50'),
  });
  const skusQuery = useQuery({
    queryKey: ['skus'],
    queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100'),
  });

  const { register, control, handleSubmit, reset, formState: { errors } } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { code: '', name: '', bomType: 'PRODUCTION', outputQty: '100.000', expectedYieldPercent: '98.000', versionNo: 1, active: true, components: [] },
  });
  const { fields, append, remove } = useFieldArray({ control, name: 'components' });

  const saveMutation = useMutation({
    mutationFn: (v: FormValues) => apiFetch<BomDto>('/masters/boms', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['boms'] }); setModalOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to save BOM'),
  });

  const columns: ColumnDef<BomDto>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'Recipe / BOM', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'type', header: 'Type', render: (r) => r.bomType },
    { key: 'out', header: 'Output SKU', render: (r) => `${r.outputSkuCode} (${r.outputQty} kg)` },
    { key: 'yield', header: 'Expected Yield %', align: 'right', render: (r) => `${r.expectedYieldPercent}%` },
    { key: 'comps', header: 'Inputs', render: (r) => r.components.map((c) => `${c.componentSkuCode}: ${c.qtyPerBatch}`).join(', ') },
  ];

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-semibold">Recipes &amp; BOMs</h1>
          <p className="text-xs text-[var(--text-muted)]">Manufacturing and packaging Bills of Materials (Besan, Atta, Sattu, Pouches)</p>
        </div>
        {canEdit && (
          <button
            type="button"
            onClick={() => {
              setErrMsg(null);
              const firstSku = skusQuery.data?.content[0]?.id ?? '';
              reset({
                code: '', name: '', bomType: 'PRODUCTION', outputSkuId: firstSku,
                outputQty: '100.000', expectedYieldPercent: '98.000', versionNo: 1, active: true,
                components: [{ componentSkuId: firstSku, qtyPerBatch: '100.000', isPackaging: false, notes: '' }],
              });
              setModalOpen(true);
            }}
            className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]"
          >
            <Plus className="h-4 w-4" aria-hidden="true" /> New BOM
          </button>
        )}
      </div>

      <DataTable caption="Bills of materials" rows={query.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={query.isLoading} />

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title="Create Production / Packaging BOM">
        <form onSubmit={handleSubmit((v) => saveMutation.mutate(v))} className="space-y-3" noValidate>
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Code" required error={errors.code?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('code')} />}</FormField>
            <FormField label="Name" required error={errors.name?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('name')} />}</FormField>
            <FormField label="BOM Type" required error={errors.bomType?.message}>
              {(id, db) => (
                <SelectInput id={id} aria-describedby={db} {...register('bomType')}>
                  <option value="PRODUCTION">PRODUCTION</option>
                  <option value="PACKAGING">PACKAGING</option>
                </SelectInput>
              )}
            </FormField>
            <FormField label="Output SKU" required error={errors.outputSkuId?.message}>
              {(id, db) => (
                <SelectInput id={id} aria-describedby={db} {...register('outputSkuId')}>
                  {(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code} — {s.name}</option>)}
                </SelectInput>
              )}
            </FormField>
            <FormField label="Batch Output Qty (kg)" required error={errors.outputQty?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('outputQty')} />}</FormField>
            <FormField label="Expected Yield %" required error={errors.expectedYieldPercent?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('expectedYieldPercent')} />}</FormField>
          </div>
          <div className="space-y-2 border-t border-[var(--border)] pt-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold">BOM Components</span>
              <button type="button" onClick={() => append({ componentSkuId: skusQuery.data?.content[0]?.id ?? '', qtyPerBatch: '10.000', isPackaging: false, notes: '' })} className="rounded border border-[var(--border)] px-2 py-1 text-xs">
                + Add Component
              </button>
            </div>
            {fields.map((f, idx) => (
              <div key={f.id} className="grid grid-cols-12 items-center gap-2">
                <div className="col-span-5">
                  <SelectInput aria-label="Component SKU" {...register(`components.${idx}.componentSkuId`)}>
                    {(skusQuery.data?.content ?? []).map((s) => <option key={s.id} value={s.id}>{s.code}</option>)}
                  </SelectInput>
                </div>
                <div className="col-span-3">
                  <TextInput aria-label="Qty per batch" placeholder="Qty" {...register(`components.${idx}.qtyPerBatch`)} />
                </div>
                <div className="col-span-3 flex items-center">
                  <ToggleSwitch label="Packaging" {...register(`components.${idx}.isPackaging`)} />
                </div>
                <div className="col-span-1">
                  <button type="button" aria-label="Remove component" onClick={() => remove(idx)} className="inline-flex h-8 w-8 items-center justify-center rounded border border-[var(--border)] text-[var(--danger)]">
                    <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                </div>
              </div>
            ))}
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setModalOpen(false)} className="rounded-md border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button>
            <button type="submit" className="rounded-md bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Save BOM</button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
