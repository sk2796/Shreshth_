import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import { ThemeSelector } from '../lib/theme';
import type { TenantDto } from '../types/erp';
import { FormField, TextInput } from '../components/FormControls';

const schema = z.object({
  name: z.string().min(1).max(180),
  gstin: z.string().regex(/^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/, 'Invalid GSTIN').optional(),
  stateCode: z.string().regex(/^$|^[0-9]{2}$/, '2 digits').optional(),
  address: z.string().max(500).optional(),
  phone: z.string().regex(/^$|^[0-9]{10}$/, 'Mobile number must be exactly 10 digits').optional(),
  email: z.string().email().or(z.literal('')).optional(),
  expectedYieldMin: z.coerce.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  expectedYieldMax: z.coerce.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
});

type FormValues = z.infer<typeof schema>;

export function TenantSettingsPage() {
  const { hasAnyRole } = useAuth();
  const isAdmin = hasAnyRole('ADMIN');
  const qc = useQueryClient();
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['tenant'],
    queryFn: () => apiFetch<TenantDto>('/tenant'),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<FormValues>({ resolver: zodResolver(schema) });

  useEffect(() => {
    if (query.data) {
      reset({
        name: query.data.name,
        gstin: query.data.gstin ?? '',
        stateCode: query.data.stateCode ?? '',
        address: query.data.address ?? '',
        phone: query.data.phone ?? '',
        email: query.data.email ?? '',
        expectedYieldMin: query.data.expectedYieldMin,
        expectedYieldMax: query.data.expectedYieldMax,
      });
    }
  }, [query.data, reset]);

  const mutation = useMutation({
    mutationFn: (v: FormValues) => apiFetch<TenantDto>('/tenant', { method: 'PUT', body: JSON.stringify(v) }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['tenant'] });
      setErrMsg(null);
      setStatusMsg('Tenant settings saved.');
    },
    onError: (e) => {
      setStatusMsg(null);
      setErrMsg(e instanceof ApiError ? e.message : 'Update failed');
    },
  });

  return (
    <div className="max-w-3xl space-y-6">
      <div>
        <h1 className="text-xl font-semibold">Tenant &amp; Mill Settings</h1>
        <p className="text-xs text-[var(--text-muted)]">Configure factory GST identity, expected milling yield thresholds, and theme</p>
      </div>

      <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5 space-y-3">
        <h2 className="text-sm font-semibold">Appearance</h2>
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="text-xs text-[var(--text-muted)]">Choose light, dark, or follow your OS color scheme</span>
          <ThemeSelector />
        </div>
      </section>

      <section className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-5">
        <h2 className="mb-4 text-sm font-semibold">Mill Profile &amp; Mass-Balance Yield Bounds</h2>
        {statusMsg && <div role="status" className="mb-3 rounded bg-emerald-500/15 p-2.5 text-xs text-emerald-700 dark:text-emerald-300">{statusMsg}</div>}
        {errMsg && <div role="alert" className="mb-3 rounded bg-[var(--danger)]/10 p-2.5 text-xs text-[var(--danger)]">{errMsg}</div>}

        <form onSubmit={handleSubmit((v) => mutation.mutate(v))} className="space-y-4" noValidate>
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Mill / Legal Name" required error={errors.name?.message}>{(id, db) => <TextInput id={id} disabled={!isAdmin} aria-describedby={db} {...register('name')} />}</FormField>
            <FormField label="GSTIN" error={errors.gstin?.message}>{(id, db) => <TextInput id={id} disabled={!isAdmin} aria-describedby={db} {...register('gstin')} />}</FormField>
            <FormField label="State Code" error={errors.stateCode?.message}>{(id, db) => <TextInput id={id} disabled={!isAdmin} aria-describedby={db} {...register('stateCode')} />}</FormField>
            <FormField label="Phone" error={errors.phone?.message}>{(id, db) => <TextInput id={id} disabled={!isAdmin} aria-describedby={db} {...register('phone')} />}</FormField>
            <FormField label="Email" error={errors.email?.message}>{(id, db) => <TextInput id={id} disabled={!isAdmin} aria-describedby={db} {...register('email')} />}</FormField>
            <FormField label="Address" error={errors.address?.message}>{(id, db) => <TextInput id={id} disabled={!isAdmin} aria-describedby={db} {...register('address')} />}</FormField>
            <FormField label="Expected Yield Min (%)" required hint="e.g. 96.000" error={errors.expectedYieldMin?.message}>{(id, db) => <TextInput id={id} disabled={!isAdmin} aria-describedby={db} {...register('expectedYieldMin')} />}</FormField>
            <FormField label="Expected Yield Max (%)" required hint="e.g. 98.000" error={errors.expectedYieldMax?.message}>{(id, db) => <TextInput id={id} disabled={!isAdmin} aria-describedby={db} {...register('expectedYieldMax')} />}</FormField>
          </div>
          {isAdmin && (
            <button type="submit" disabled={mutation.isPending} className="rounded-md bg-[var(--accent)] px-4 py-2 text-xs font-medium text-[var(--accent-fg)]">
              {mutation.isPending ? 'Saving...' : 'Save Settings'}
            </button>
          )}
        </form>
      </section>
    </div>
  );
}
