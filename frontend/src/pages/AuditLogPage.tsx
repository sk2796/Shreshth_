import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { apiFetch } from '../lib/api';
import type { AuditEventDto, PageResponse } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { TextInput } from '../components/FormControls';

export function AuditLogPage() {
  const [entityType, setEntityType] = useState('');
  const [actor, setActor] = useState('');
  const [page, setPage] = useState(0);

  const query = useQuery({
    queryKey: ['audit-events', entityType, actor, page],
    queryFn: () => {
      const params = new URLSearchParams({ page: String(page), size: '25' });
      if (entityType.trim()) params.set('entityType', entityType.trim());
      if (actor.trim()) params.set('actor', actor.trim());
      return apiFetch<PageResponse<AuditEventDto>>(`/audit-events?${params.toString()}`);
    },
  });

  const columns: ColumnDef<AuditEventDto>[] = [
    { key: 'when', header: 'Timestamp', render: (r) => <span className="font-mono text-xs">{new Date(r.occurredAt).toLocaleString()}</span> },
    { key: 'actor', header: 'Who', render: (r) => <span className="font-medium">{r.actor}</span> },
    { key: 'action', header: 'Action', render: (r) => <span className="rounded bg-[var(--surface-muted)] px-2 py-0.5 text-xs font-medium">{r.action}</span> },
    { key: 'entity', header: 'Entity', render: (r) => `${r.entityType} (${r.entityId.slice(0, 8)}...)` },
    { key: 'summary', header: 'Summary', render: (r) => r.summary || '—' },
    {
      key: 'diff',
      header: 'Old → New',
      render: (r) => (
        <span className="block max-w-xs truncate font-mono text-[11px] text-[var(--text-muted)]">
          {r.oldValue || r.newValue ? `${r.oldValue ?? '∅'} → ${r.newValue ?? '∅'}` : '—'}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Audit Trail</h1>
        <p className="text-xs text-[var(--text-muted)]">Immutable tenant-scoped log of all entity and security events</p>
      </div>

      <div className="flex flex-wrap gap-3">
        <TextInput
          aria-label="Filter by entity type"
          placeholder="Entity type (e.g. Farmer, User)"
          value={entityType}
          onChange={(e) => { setEntityType(e.target.value); setPage(0); }}
          className="max-w-xs"
        />
        <TextInput
          aria-label="Filter by actor"
          placeholder="Actor username"
          value={actor}
          onChange={(e) => { setActor(e.target.value); setPage(0); }}
          className="max-w-xs"
        />
      </div>

      <DataTable
        caption="Audit events log"
        rows={query.data?.content ?? []}
        columns={columns}
        rowKey={(r) => r.id}
        isLoading={query.isLoading}
        page={query.data?.page ?? 0}
        totalPages={query.data?.totalPages ?? 1}
        totalElements={query.data?.totalElements}
        onPageChange={setPage}
      />
    </div>
  );
}
