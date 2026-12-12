import { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { FileDown, Upload } from 'lucide-react';
import { apiFetch, ApiError, downloadAuthorizedFile, getStoredAuth } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { ImportResultDto, ReportTableDto } from '../types/erp';
import { SelectInput } from '../components/FormControls';

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? '/api/v1';

const EXPORT_RESOURCES = [
  { key: 'yield-wastage', label: 'Milling Yield & Wastage Register' },
  { key: 'stock-valuation', label: 'Inventory Valuation & Reorder' },
  { key: 'gst-sales', label: 'GST Output Tax Register' },
  { key: 'receivables-ageing', label: 'Receivables Ageing' },
  { key: 'farmers', label: 'Farmers & Vendors Master' },
  { key: 'customers', label: 'Customers Master' },
  { key: 'skus', label: 'Products & SKUs Master' },
  { key: 'production', label: 'Production Orders' },
  { key: 'sales-invoices', label: 'Sales Invoices' },
];

export function ReportsPage() {
  const { hasAnyRole } = useAuth();
  const canImport = hasAnyRole('ADMIN', 'PURCHASE', 'SALES', 'ACCOUNTS');
  const [reportType, setReportType] = useState<'yield-wastage' | 'stock-valuation' | 'gst-sales'>('yield-wastage');
  const [exportRes, setExportRes] = useState('yield-wastage');
  const [importEntity, setImportEntity] = useState<'farmers' | 'customers'>('farmers');
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [importResult, setImportResult] = useState<ImportResultDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const reportQuery = useQuery({
    queryKey: ['mis-report', reportType],
    queryFn: () => apiFetch<ReportTableDto>(`/reports/${reportType}`),
  });

  const importMut = useMutation({
    mutationFn: async () => {
      if (!selectedFile) throw new Error('Select a .xlsx or .csv file');
      const formData = new FormData();
      formData.append('file', selectedFile);
      const auth = getStoredAuth();
      const headers = new Headers();
      if (auth?.accessToken) headers.set('Authorization', `Bearer ${auth.accessToken}`);
      const res = await fetch(`${API_BASE}/import-export/import/${importEntity}`, {
        method: 'POST',
        headers,
        body: formData,
      });
      if (!res.ok) throw new ApiError(res.status, `Import failed (${res.status})`);
      return (await res.json()) as ImportResultDto;
    },
    onSuccess: (data) => {
      setErrMsg(null);
      setImportResult(data);
    },
    onError: (e) => setErrMsg(e instanceof Error ? e.message : 'Import failed'),
  });

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-lg font-semibold">MIS Reports, Bulk Import &amp; Exports</h1>
        <p className="text-xs text-[var(--text-muted)]">
          View statutory &amp; operational registers, export any list to Excel (.xlsx), CSV, or PDF, and bulk import masters with row-level error reports.
        </p>
      </div>

      {errMsg && <p className="rounded-lg bg-[var(--danger)]/10 px-3 py-2 text-sm text-[var(--danger)]">{errMsg}</p>}

      <section className="space-y-3 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap gap-2">
            {([
              ['yield-wastage', 'Yield & Wastage'],
              ['stock-valuation', 'Stock Valuation'],
              ['gst-sales', 'GST Sales Register'],
            ] as const).map(([key, label]) => (
              <button key={key} type="button" onClick={() => setReportType(key)} className={`rounded-lg px-3 py-1.5 text-xs font-medium ${reportType === key ? 'bg-[var(--accent)] text-[var(--accent-fg)]' : 'bg-[var(--surface-muted)] text-[var(--text)]'}`}>
                {label}
              </button>
            ))}
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <SelectInput value={exportRes} onChange={(e) => setExportRes(e.target.value)} className="w-56 text-xs">
              {EXPORT_RESOURCES.map((r) => <option key={r.key} value={r.key}>{r.label}</option>)}
            </SelectInput>
            {(['xlsx', 'csv', 'pdf'] as const).map((fmt) => (
              <button
                key={fmt}
                type="button"
                onClick={() => downloadAuthorizedFile(`/import-export/export/${exportRes}?format=${fmt}`, `${exportRes}.${fmt}`).catch((e) => setErrMsg(e.message))}
                className="inline-flex items-center gap-1 rounded-lg border border-[var(--border)] px-2.5 py-1.5 text-xs font-medium uppercase hover:border-[var(--accent)]"
              >
                <FileDown className="h-3.5 w-3.5" /> {fmt}
              </button>
            ))}
          </div>
        </div>

        {reportQuery.data && (
          <div className="overflow-x-auto rounded-lg border border-[var(--border)]">
            <table className="w-full text-left text-xs">
              <caption className="sr-only">{reportQuery.data.title}</caption>
              <thead className="bg-[var(--surface-muted)]">
                <tr>
                  {reportQuery.data.columns.map((c) => <th key={c} className="px-3 py-2 font-semibold">{c}</th>)}
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--border)]">
                {reportQuery.data.rows.length === 0 ? (
                  <tr><td colSpan={reportQuery.data.columns.length} className="px-3 py-4 text-center text-[var(--text-muted)]">No rows found.</td></tr>
                ) : (
                  reportQuery.data.rows.map((row, idx) => (
                    <tr key={idx} className="hover:bg-[var(--surface-muted)]/50">
                      {row.map((val, cIdx) => <td key={cIdx} className="px-3 py-2 font-mono">{val}</td>)}
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {canImport && (
        <section className="space-y-3 rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4">
          <h2 className="text-sm font-semibold">Bulk Import (.xlsx / .csv) with Row Validation</h2>
          <div className="flex flex-wrap items-center gap-3">
            <SelectInput value={importEntity} onChange={(e) => setImportEntity(e.target.value as 'farmers' | 'customers')} className="w-48 text-xs">
              <option value="farmers">Farmers &amp; Vendors</option>
              <option value="customers">Customers</option>
            </SelectInput>
            <button
              type="button"
              onClick={() => downloadAuthorizedFile(`/import-export/templates/${importEntity}?format=xlsx`, `${importEntity}_template.xlsx`).catch((e) => setErrMsg(e.message))}
              className="inline-flex items-center gap-1 rounded-lg border border-[var(--border)] px-3 py-1.5 text-xs"
            >
              <FileDown className="h-3.5 w-3.5" /> XLSX Template
            </button>
            <button
              type="button"
              onClick={() => downloadAuthorizedFile(`/import-export/templates/${importEntity}?format=csv`, `${importEntity}_template.csv`).catch((e) => setErrMsg(e.message))}
              className="inline-flex items-center gap-1 rounded-lg border border-[var(--border)] px-3 py-1.5 text-xs"
            >
              <FileDown className="h-3.5 w-3.5" /> CSV Template
            </button>
            <input
              type="file"
              accept=".xlsx,.csv"
              onChange={(e) => setSelectedFile(e.target.files?.[0] ?? null)}
              className="text-xs"
            />
            <button
              type="button"
              disabled={!selectedFile || importMut.isPending}
              onClick={() => importMut.mutate()}
              className="inline-flex items-center gap-1.5 rounded-lg bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)] disabled:opacity-50"
            >
              <Upload className="h-3.5 w-3.5" /> Upload &amp; Import
            </button>
          </div>

          {importResult && (
            <div className="space-y-2 rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-3 text-xs">
              <p>
                Processed <strong>{importResult.totalRows}</strong> rows: <strong className="text-emerald-600 dark:text-emerald-400">{importResult.importedCount} imported</strong> ·{' '}
                <strong className={importResult.failedCount > 0 ? 'text-[var(--danger)]' : ''}>{importResult.failedCount} failed</strong>
              </p>
              {importResult.errors.length > 0 && (
                <ul className="space-y-1 text-[var(--danger)]">
                  {importResult.errors.map((err) => (
                    <li key={`${err.rowNumber}-${err.identifier}`}>Row {err.rowNumber} ({err.identifier}): {err.error}</li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </section>
      )}
    </div>
  );
}
