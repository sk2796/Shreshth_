import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Cloud, CloudOff, DatabaseBackup, Download, RefreshCw, RotateCcw } from 'lucide-react';
import { apiFetch, ApiError, downloadAuthorizedFile } from '../lib/api';
import { DataTable, type ColumnDef } from '../components/DataTable';

interface PlatformBackupDto {
  id: string;
  fileName: string;
  sizeBytes: number;
  backupType: string;
  status: string;
  notes?: string;
  createdBy: string;
  createdAt: string;
}

interface PlatformSyncRunDto {
  id: string;
  targetUrl: string;
  direction: string;
  status: string;
  recordsSynced: number;
  message?: string;
  startedAt: string;
  completedAt?: string;
}

interface SyncStatusDto {
  cloudSyncConfigured: boolean;
  autoSyncEnabled: boolean;
  online: boolean;
  lastSuccessfulSyncAt?: string;
  recentRuns: PlatformSyncRunDto[];
}

export function BackupSyncPage() {
  const qc = useQueryClient();
  const [banner, setBanner] = useState<string | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const backupsQuery = useQuery({
    queryKey: ['platform-backups'],
    queryFn: () => apiFetch<PlatformBackupDto[]>('/platform/backups'),
  });

  const syncQuery = useQuery({
    queryKey: ['platform-sync-status'],
    queryFn: () => apiFetch<SyncStatusDto>('/platform/sync/status'),
  });

  const createBackupMut = useMutation({
    mutationFn: () => apiFetch<PlatformBackupDto>('/platform/backups', { method: 'POST' }),
    onSuccess: (b) => {
      qc.invalidateQueries({ queryKey: ['platform-backups'] });
      setErrMsg(null);
      setBanner(`Backup ${b.fileName}: ${b.status}`);
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Backup failed'),
  });

  const syncNowMut = useMutation({
    mutationFn: () => apiFetch<PlatformSyncRunDto>('/platform/sync/now', { method: 'POST' }),
    onSuccess: (r) => {
      qc.invalidateQueries({ queryKey: ['platform-sync-status'] });
      setErrMsg(null);
      setBanner(`Cloud sync ${r.status}: ${r.message ?? ''}`);
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Cloud sync failed'),
  });

  const restoreMut = useMutation({
    mutationFn: (id: string) => apiFetch<{ message: string }>(`/platform/backups/${id}/restore`, { method: 'POST' }),
    onSuccess: (res) => {
      setErrMsg(null);
      setBanner(res.message);
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Restore failed'),
  });

  const backupCols: ColumnDef<PlatformBackupDto>[] = [
    { key: 'file', header: 'Backup File', render: (b) => <span className="font-mono text-xs font-semibold">{b.fileName}</span> },
    { key: 'type', header: 'Type', render: (b) => b.backupType },
    {
      key: 'status',
      header: 'Status',
      render: (b) => (
        <span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${
          b.status === 'COMPLETED' ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300' : 'bg-rose-100 text-rose-800'
        }`}>{b.status}</span>
      ),
    },
    { key: 'size', header: 'Size', align: 'right', render: (b) => `${(b.sizeBytes / 1024).toFixed(1)} KB` },
    { key: 'created', header: 'Created At', render: (b) => new Date(b.createdAt).toLocaleString() },
    {
      key: 'actions',
      header: 'Actions',
      render: (b) => b.status === 'COMPLETED' ? (
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => downloadAuthorizedFile(`/platform/backups/${b.id}/download`, b.fileName)}
            className="inline-flex items-center gap-1 rounded border border-slate-300 px-2 py-1 text-xs hover:bg-slate-50 dark:border-slate-700"
          >
            <Download className="h-3 w-3" /> Download
          </button>
          <button
            type="button"
            onClick={() => {
              if (window.confirm(`Restore database from ${b.fileName}? Current data will be replaced.`)) {
                restoreMut.mutate(b.id);
              }
            }}
            className="inline-flex items-center gap-1 rounded border border-amber-300 px-2 py-1 text-xs text-amber-800 hover:bg-amber-50 dark:border-amber-800 dark:text-amber-300"
          >
            <RotateCcw className="h-3 w-3" /> Restore
          </button>
        </div>
      ) : <span className="text-xs text-slate-400">{b.notes ?? '—'}</span>,
    },
  ];

  const syncCols: ColumnDef<PlatformSyncRunDto>[] = [
    { key: 'started', header: 'Started', render: (r) => new Date(r.startedAt).toLocaleString() },
    { key: 'target', header: 'Cloud Target', render: (r) => <span className="font-mono text-xs">{r.targetUrl}</span> },
    {
      key: 'status',
      header: 'Status',
      render: (r) => (
        <span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${
          r.status === 'SUCCESS' ? 'bg-emerald-100 text-emerald-800' :
          r.status === 'OFFLINE' ? 'bg-amber-100 text-amber-800' : 'bg-slate-100 text-slate-700'
        }`}>{r.status}</span>
      ),
    },
    { key: 'records', header: 'Checkpoints', align: 'right', render: (r) => r.recordsSynced },
    { key: 'msg', header: 'Message', render: (r) => <span className="text-xs text-slate-600 dark:text-slate-300">{r.message ?? '—'}</span> },
  ];

  const sync = syncQuery.data;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 dark:text-slate-100">Backup & Cloud Sync</h1>
          <p className="text-sm text-slate-500">Offline-first local PostgreSQL persistence, backups, and automatic cloud sync.</p>
        </div>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => syncNowMut.mutate()}
            disabled={syncNowMut.isPending}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 px-3 py-2 text-sm font-medium hover:bg-slate-50 dark:border-slate-700"
          >
            <RefreshCw className="h-4 w-4" /> Sync to Cloud Now
          </button>
          <button
            type="button"
            onClick={() => createBackupMut.mutate()}
            disabled={createBackupMut.isPending}
            className="inline-flex items-center gap-1.5 rounded-lg bg-amber-700 px-3 py-2 text-sm font-medium text-white hover:bg-amber-800"
          >
            <DatabaseBackup className="h-4 w-4" /> Backup Now
          </button>
        </div>
      </div>

      {banner && <div className="rounded-lg border border-emerald-300 bg-emerald-50 px-4 py-2 text-sm text-emerald-800">{banner}</div>}
      {errMsg && <div className="rounded-lg border border-rose-300 bg-rose-50 px-4 py-2 text-sm text-rose-800">{errMsg}</div>}

      <div className="grid gap-4 md:grid-cols-3">
        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="flex items-center gap-2 text-xs font-semibold uppercase text-slate-500">
            {sync?.online ? <Cloud className="h-4 w-4 text-emerald-600" /> : <CloudOff className="h-4 w-4 text-amber-600" />}
            Cloud Connectivity
          </div>
          <div className="mt-2 text-lg font-bold">{sync?.online ? 'Online & Reachable' : 'Offline / Local Mode'}</div>
          <p className="mt-1 text-xs text-slate-500">
            {sync?.cloudSyncConfigured ? 'Cloud target configured' : 'No cloud sync URL configured (app.platform.cloud-sync-url)'}
          </p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="text-xs font-semibold uppercase text-slate-500">Last Successful Sync</div>
          <div className="mt-2 text-lg font-bold">
            {sync?.lastSuccessfulSyncAt ? new Date(sync.lastSuccessfulSyncAt).toLocaleString() : 'Never'}
          </div>
          <p className="mt-1 text-xs text-slate-500">Auto-sync: {sync?.autoSyncEnabled ? 'Enabled' : 'Manual'}</p>
        </div>

        <div className="rounded-xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
          <div className="text-xs font-semibold uppercase text-slate-500">Local Backups</div>
          <div className="mt-2 text-lg font-bold">{backupsQuery.data?.length ?? 0} archives</div>
          <p className="mt-1 text-xs text-slate-500">PostgreSQL custom dump format (.dump)</p>
        </div>
      </div>

      <DataTable
        caption="Database Backups"
        rows={backupsQuery.data ?? []}
        columns={backupCols}
        rowKey={(b) => b.id}
        emptyMessage="No backups created yet."
      />

      <DataTable
        caption="Recent Cloud Sync Runs"
        rows={sync?.recentRuns ?? []}
        columns={syncCols}
        rowKey={(r) => r.id}
        emptyMessage="No cloud sync runs recorded yet."
      />
    </div>
  );
}
