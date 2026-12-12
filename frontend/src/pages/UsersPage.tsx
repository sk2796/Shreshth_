import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus, Unlock } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import type { PageResponse, Role, UserDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

const ROLES: Role[] = ['ADMIN', 'PURCHASE', 'STOREKEEPER', 'PRODUCTION', 'PACKAGING', 'SALES', 'DISPATCH', 'ACCOUNTS', 'VIEWER'];

const createSchema = z.object({
  username: z.string().min(3).max(80),
  email: z.string().email(),
  fullName: z.string().min(1).max(160),
  password: z.string().min(8).max(128),
  role: z.enum(['ADMIN', 'PURCHASE', 'STOREKEEPER', 'PRODUCTION', 'PACKAGING', 'SALES', 'DISPATCH', 'ACCOUNTS', 'VIEWER']),
});

type CreateValues = z.infer<typeof createSchema>;

export function UsersPage() {
  const qc = useQueryClient();
  const [modalOpen, setModalOpen] = useState(false);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const query = useQuery({
    queryKey: ['users'],
    queryFn: () => apiFetch<PageResponse<UserDto>>('/users?size=50'),
  });

  const { register, handleSubmit, reset, formState: { errors } } = useForm<CreateValues>({
    resolver: zodResolver(createSchema),
    defaultValues: { username: '', email: '', fullName: '', password: '', role: 'VIEWER' },
  });

  const createMutation = useMutation({
    mutationFn: (v: CreateValues) => apiFetch<UserDto>('/users', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['users'] }); setModalOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to create user'),
  });

  const unlockMutation = useMutation({
    mutationFn: (id: string) => apiFetch<UserDto>(`/users/${id}/unlock`, { method: 'POST' }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['users'] }),
  });

  const columns: ColumnDef<UserDto>[] = [
    { key: 'username', header: 'Username', render: (r) => <span className="font-mono text-xs font-medium">{r.username}</span> },
    { key: 'fullName', header: 'Full Name', render: (r) => <span className="font-medium">{r.fullName}</span> },
    { key: 'email', header: 'Email', render: (r) => r.email },
    { key: 'role', header: 'Role', render: (r) => <span className="rounded bg-[var(--surface-muted)] px-2 py-0.5 text-xs font-medium">{r.role}</span> },
    { key: 'status', header: 'Status', render: (r) => (r.lockedUntil ? 'Locked' : r.active ? 'Active' : 'Disabled') },
    {
      key: 'actions', header: 'Actions', align: 'right',
      render: (r) =>
        r.lockedUntil ? (
          <button type="button" onClick={() => unlockMutation.mutate(r.id)} className="inline-flex items-center gap-1 rounded border border-[var(--border)] px-2.5 py-1 text-xs">
            <Unlock className="h-3 w-3" aria-hidden="true" /> Unlock
          </button>
        ) : (
          <span className="text-xs text-[var(--text-muted)]">—</span>
        ),
    },
  ];

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-semibold">Users &amp; Roles</h1>
          <p className="text-xs text-[var(--text-muted)]">Tenant-isolated user directory and RBAC management</p>
        </div>
        <button type="button" onClick={() => { setErrMsg(null); reset({ username: '', email: '', fullName: '', password: '', role: 'VIEWER' }); setModalOpen(true); }} className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]">
          <Plus className="h-4 w-4" aria-hidden="true" /> Add User
        </button>
      </div>

      <DataTable caption="Tenant users list" rows={query.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={query.isLoading} />

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} title="New User">
        <form onSubmit={handleSubmit((v) => createMutation.mutate(v))} className="space-y-3" noValidate>
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <FormField label="Username" required error={errors.username?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('username')} />}</FormField>
          <FormField label="Full Name" required error={errors.fullName?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...register('fullName')} />}</FormField>
          <FormField label="Email" required error={errors.email?.message}>{(id, db) => <TextInput id={id} type="email" aria-describedby={db} {...register('email')} />}</FormField>
          <FormField label="Password" required error={errors.password?.message}>{(id, db) => <TextInput id={id} type="password" aria-describedby={db} {...register('password')} />}</FormField>
          <FormField label="Role" required error={errors.role?.message}>
            {(id, db) => (
              <SelectInput id={id} aria-describedby={db} {...register('role')}>
                {ROLES.map((role) => <option key={role} value={role}>{role}</option>)}
              </SelectInput>
            )}
          </FormField>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setModalOpen(false)} className="rounded-md border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button>
            <button type="submit" className="rounded-md bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Create User</button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
