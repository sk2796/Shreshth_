import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { apiFetch } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { ApprovalLogDto, PageResponse } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';

export function ApprovalsPage() {
  const { hasAnyRole } = useAuth();
  const isAdmin = hasAnyRole('ADMIN');
  const qc = useQueryClient();

  const query = useQuery({
    queryKey: ['approvals'],
    queryFn: () => apiFetch<PageResponse<ApprovalLogDto>>('/approvals?size=50'),
  });

  const decide = useMutation({
    mutationFn: ({ id, action }: { id: string; action: 'approve' | 'reject' }) =>
      apiFetch(`/approvals/${id}/${action}`, { method: 'POST', body: JSON.stringify({ comments: action }) }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['approvals'] }),
  });

  const columns: ColumnDef<ApprovalLogDto>[] = [
    { key: 'when', header: 'Requested', render: (r) => new Date(r.requestedAt).toLocaleString() },
    { key: 'type', header: 'Control Type', render: (r) => <span className="font-medium">{r.approvalType}</span> },
    { key: 'ref', header: 'Reference', render: (r) => `${r.referenceType} (${r.referenceId.slice(0, 8)}...)` },
    { key: 'by', header: 'Requested By', render: (r) => r.requestedBy },
    { key: 'reason', header: 'Reason', render: (r) => r.reason || '—' },
    { key: 'status', header: 'Status', render: (r) => r.status },
    {
      key: 'act', header: 'Action', align: 'right',
      render: (r) =>
        r.status === 'PENDING' && isAdmin ? (
          <div className="flex justify-end gap-1.5">
            <button type="button" onClick={() => decide.mutate({ id: r.id, action: 'approve' })} className="rounded bg-[var(--accent)] px-2.5 py-1 text-xs font-medium text-[var(--accent-fg)]">Approve</button>
            <button type="button" onClick={() => decide.mutate({ id: r.id, action: 'reject' })} className="rounded border border-[var(--border)] px-2.5 py-1 text-xs">Reject</button>
          </div>
        ) : (
          <span className="text-xs text-[var(--text-muted)]">{r.approvedBy ?? '—'}</span>
        ),
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Approvals &amp; Controls</h1>
        <p className="text-xs text-[var(--text-muted)]">Governance queue for rate variances, stock adjustments, overrides, and manual journals</p>
      </div>
      <DataTable caption="Approval log" rows={query.data?.content ?? []} columns={columns} rowKey={(r) => r.id} isLoading={query.isLoading} />
    </div>
  );
}
