import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Search } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { FarmerDto, PageResponse } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, TextInput } from '../components/FormControls';

const farmerSchema = z.object({
  code: z.string().min(1, 'Code is required').max(30),
  name: z.string().min(1, 'Name is required').max(160),
  phone: z.string().regex(/^[0-9]{10}$/, 'Mobile number must be exactly 10 digits'),
  village: z.string().max(120).optional(),
  district: z.string().max(120).optional(),
  state: z.string().max(80).optional(),
  address: z.string().max(400).optional(),
  bankAccountNo: z.string().max(34).optional(),
  ifscCode: z.string().max(15).optional(),
  upiId: z.string().max(100).optional(),
  openingBalance: z.string().regex(/^-?\d+(\.\d{1,2})?$/, 'Use up to 2 decimals'),
  active: z.boolean(),
});

type FarmerForm = z.infer<typeof farmerSchema>;

export function FarmersPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'PURCHASE');
  const qc = useQueryClient();
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<FarmerDto | null>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['farmers', search, page],
    queryFn: () =>
      apiFetch<PageResponse<FarmerDto>>(
        `/masters/farmers?page=${page}&size=15&search=${encodeURIComponent(search)}`
      ),
  });

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<FarmerForm>({
    resolver: zodResolver(farmerSchema),
    defaultValues: {
      code: '',
      name: '',
      phone: '',
      village: '',
      district: '',
      state: 'Madhya Pradesh',
      openingBalance: '0.00',
      active: true,
    },
  });

  const saveMutation = useMutation({
    mutationFn: (values: FarmerForm) => {
      if (editing) {
        return apiFetch<FarmerDto>(`/masters/farmers/${editing.id}`, {
          method: 'PUT',
          body: JSON.stringify(values),
        });
      }
      return apiFetch<FarmerDto>('/masters/farmers', {
        method: 'POST',
        body: JSON.stringify(values),
      });
    },
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['farmers'] });
      setModalOpen(false);
    },
    onError: (err) => {
      setFormError(err instanceof ApiError ? err.message : 'Failed to save farmer');
    },
  });

  const openCreate = () => {
    setEditing(null);
    setFormError(null);
    reset({
      code: '',
      name: '',
      phone: '',
      village: '',
      district: '',
      state: 'Madhya Pradesh',
      address: '',
      bankAccountNo: '',
      ifscCode: '',
      upiId: '',
      openingBalance: '0.00',
      active: true,
    });
    setModalOpen(true);
  };

  const openEdit = (farmer: FarmerDto) => {
    setEditing(farmer);
    setFormError(null);
    reset({
      code: farmer.code,
      name: farmer.name,
      phone: farmer.phone,
      village: farmer.village ?? '',
      district: farmer.district ?? '',
      state: farmer.state ?? '',
      address: farmer.address ?? '',
      bankAccountNo: farmer.bankAccountNo ?? '',
      ifscCode: farmer.ifscCode ?? '',
      upiId: farmer.upiId ?? '',
      openingBalance: farmer.openingBalance,
      active: farmer.active,
    });
    setModalOpen(true);
  };

  const columns: ColumnDef<FarmerDto>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'Farmer Name', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'phone', header: 'Phone', render: (r) => r.phone },
    { key: 'location', header: 'Village / District', render: (r) => [r.village, r.district].filter(Boolean).join(', ') || '—' },
    { key: 'opening', header: 'Opening Due (₹)', align: 'right', render: (r) => r.openingBalance },
    {
      key: 'status',
      header: 'Status',
      render: (r) => (
        <span className={`inline-flex rounded-full px-2 py-0.5 text-xs font-medium ${r.active ? 'bg-emerald-500/15 text-emerald-600 dark:text-emerald-400' : 'bg-zinc-500/15 text-[var(--text-muted)]'}`}>
          {r.active ? 'Active' : 'Inactive'}
        </span>
      ),
    },
    ...(canEdit
      ? [
          {
            key: 'actions',
            header: 'Actions',
            align: 'right' as const,
            render: (r: FarmerDto) => (
              <button
                type="button"
                onClick={() => openEdit(r)}
                className="rounded border border-[var(--border)] px-2.5 py-1 text-xs font-medium hover:bg-[var(--surface-muted)]"
              >
                Edit
              </button>
            ),
          },
        ]
      : []),
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Farmers &amp; Suppliers</h1>
          <p className="text-xs text-[var(--text-muted)]">Raw wheat suppliers for weighbridge procurement</p>
        </div>
        {canEdit && (
          <button
            type="button"
            onClick={openCreate}
            className="inline-flex items-center gap-1.5 rounded-md bg-[var(--accent)] px-3.5 py-2 text-xs font-medium text-[var(--accent-fg)]"
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            Add Farmer
          </button>
        )}
      </div>

      <div className="relative max-w-sm">
        <Search className="pointer-events-none absolute top-2.5 left-3 h-4 w-4 text-[var(--text-muted)]" aria-hidden="true" />
        <TextInput
          type="search"
          aria-label="Search farmers"
          placeholder="Search code, name, phone, village..."
          value={search}
          onChange={(e) => {
            setSearch(e.target.value);
            setPage(0);
          }}
          className="pl-9"
        />
      </div>

      <DataTable
        caption="Farmers and suppliers directory"
        rows={query.data?.content ?? []}
        columns={columns}
        rowKey={(r) => r.id}
        isLoading={query.isLoading}
        page={query.data?.page ?? 0}
        totalPages={query.data?.totalPages ?? 1}
        totalElements={query.data?.totalElements}
        onPageChange={setPage}
      />

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title={editing ? 'Edit Farmer' : 'New Farmer'}>
        <form onSubmit={handleSubmit((v) => saveMutation.mutate(v))} className="space-y-3" noValidate>
          {formError && (
            <div role="alert" className="rounded-md border border-[var(--danger)]/40 bg-[var(--danger)]/10 px-3 py-2 text-xs text-[var(--danger)]">
              {formError}
            </div>
          )}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Code" required error={errors.code?.message}>
              {(id, db) => <TextInput id={id} aria-describedby={db} {...register('code')} />}
            </FormField>
            <FormField label="Name" required error={errors.name?.message}>
              {(id, db) => <TextInput id={id} aria-describedby={db} {...register('name')} />}
            </FormField>
            <FormField label="Phone" required error={errors.phone?.message}>
              {(id, db) => <TextInput id={id} aria-describedby={db} {...register('phone')} />}
            </FormField>
            <FormField label="Opening Due (₹)" required error={errors.openingBalance?.message}>
              {(id, db) => <TextInput id={id} aria-describedby={db} {...register('openingBalance')} />}
            </FormField>
            <FormField label="Village" error={errors.village?.message}>
              {(id, db) => <TextInput id={id} aria-describedby={db} {...register('village')} />}
            </FormField>
            <FormField label="District" error={errors.district?.message}>
              {(id, db) => <TextInput id={id} aria-describedby={db} {...register('district')} />}
            </FormField>
            <FormField label="State" error={errors.state?.message}>
              {(id, db) => <TextInput id={id} aria-describedby={db} {...register('state')} />}
            </FormField>
            <FormField label="UPI ID" error={errors.upiId?.message}>
              {(id, db) => <TextInput id={id} aria-describedby={db} {...register('upiId')} />}
            </FormField>
          </div>
          <label className="flex items-center gap-2 text-xs font-medium">
            <input type="checkbox" {...register('active')} />
            Active supplier
          </label>
          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={() => setModalOpen(false)}
              className="rounded-md border border-[var(--border)] px-3.5 py-2 text-xs font-medium"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={isSubmitting || saveMutation.isPending}
              className="rounded-md bg-[var(--accent)] px-3.5 py-2 text-xs font-medium text-[var(--accent-fg)]"
            >
              {saveMutation.isPending ? 'Saving...' : 'Save Farmer'}
            </button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
