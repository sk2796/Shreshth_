import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { apiFetch } from '../lib/api';
import type { JournalEntryDto, LedgerAccountDto, PageResponse, TrialBalanceRow } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';

export function AccountingPage() {
  const [tab, setTab] = useState<'tb' | 'journals' | 'accounts' | 'cashbook'>('tb');

  const tbQuery = useQuery({ queryKey: ['trial-balance'], queryFn: () => apiFetch<TrialBalanceRow[]>('/accounting/trial-balance') });
  const jQuery = useQuery({ queryKey: ['journals'], queryFn: () => apiFetch<PageResponse<JournalEntryDto>>('/accounting/journals?size=50') });
  const accQuery = useQuery({ queryKey: ['gl-accounts'], queryFn: () => apiFetch<PageResponse<LedgerAccountDto>>('/accounting/accounts?size=100') });
  const cbQuery = useQuery({ queryKey: ['cashbook'], queryFn: () => apiFetch<any[]>('/accounting/cashbook') });

  const tbCols: ColumnDef<TrialBalanceRow>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.accountCode}</span> },
    { key: 'name', header: 'Ledger Account', render: (r) => r.accountName },
    { key: 'type', header: 'Type', render: (r) => `${r.accountType} (${r.accountGroup})` },
    { key: 'dr', header: 'Debit (₹)', align: 'right', render: (r) => r.totalDebit },
    { key: 'cr', header: 'Credit (₹)', align: 'right', render: (r) => r.totalCredit },
    { key: 'net', header: 'Net (₹)', align: 'right', render: (r) => <span className="font-mono font-medium">{r.netBalance}</span> },
  ];

  const jCols: ColumnDef<JournalEntryDto>[] = [
    { key: 'no', header: 'Entry No', render: (r) => <span className="font-mono text-xs font-medium">{r.entryNo}</span> },
    { key: 'date', header: 'Date', render: (r) => r.entryDate },
    { key: 'src', header: 'Source', render: (r) => r.sourceType },
    { key: 'desc', header: 'Description', render: (r) => r.description },
    { key: 'lines', header: 'Postings', render: (r) => r.lines.map((l) => `${l.accountCode}: ${Number(l.debit) > 0 ? `Dr ${l.debit}` : `Cr ${l.credit}`}`).join(' | ') },
    { key: 'amt', header: 'Amount (₹)', align: 'right', render: (r) => r.totalDebit },
  ];

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-semibold">Double-Entry Accounting &amp; GL</h1>
        <p className="text-xs text-[var(--text-muted)]">Automated balanced journals, Chart of Accounts, Trial Balance, and Cashbook/Bankbook</p>
      </div>

      <div role="tablist" className="inline-flex flex-wrap rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-0.5 text-xs">
        {([
          ['tb', 'Trial Balance'],
          ['journals', `Journals (${jQuery.data?.totalElements ?? 0})`],
          ['accounts', `Chart of Accounts (${accQuery.data?.totalElements ?? 0})`],
          ['cashbook', `Cash & Bank Book (${cbQuery.data?.length ?? 0})`],
        ] as const).map(([k, l]) => (
          <button key={k} role="tab" type="button" aria-selected={tab === k} onClick={() => setTab(k)} className={`rounded-md px-3 py-1.5 font-medium ${tab === k ? 'bg-[var(--surface)] text-[var(--text)]' : 'text-[var(--text-muted)]'}`}>
            {l}
          </button>
        ))}
      </div>

      {tab === 'tb' && <DataTable caption="Trial balance" rows={tbQuery.data ?? []} columns={tbCols} rowKey={(r) => r.accountId} isLoading={tbQuery.isLoading} />}
      {tab === 'journals' && <DataTable caption="Journal entries" rows={jQuery.data?.content ?? []} columns={jCols} rowKey={(r) => r.id} isLoading={jQuery.isLoading} />}
      {tab === 'accounts' && (
        <DataTable
          caption="Chart of accounts"
          rows={accQuery.data?.content ?? []}
          rowKey={(r) => r.id}
          isLoading={accQuery.isLoading}
          columns={[
            { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
            { key: 'name', header: 'Account Name', render: (r) => r.name },
            { key: 'type', header: 'Type', render: (r) => r.accountType },
            { key: 'grp', header: 'Group', render: (r) => r.accountGroup },
            { key: 'sys', header: 'System Role', render: (r) => r.systemRole ?? 'Custom' },
          ]}
        />
      )}
      {tab === 'cashbook' && (
        <DataTable
          caption="Cash and bank book"
          rows={cbQuery.data ?? []}
          rowKey={(r) => `${r.journalId}-${r.accountCode}`}
          isLoading={cbQuery.isLoading}
          columns={[
            { key: 'no', header: 'Entry No', render: (r) => <span className="font-mono text-xs">{r.entryNo}</span> },
            { key: 'date', header: 'Date', render: (r) => r.entryDate },
            { key: 'acc', header: 'Cash / Bank Account', render: (r) => `${r.accountCode} — ${r.accountName}` },
            { key: 'desc', header: 'Narration', render: (r) => r.description },
            { key: 'dr', header: 'Receipt (Dr ₹)', align: 'right', render: (r) => r.debit },
            { key: 'cr', header: 'Payment (Cr ₹)', align: 'right', render: (r) => r.credit },
          ]}
        />
      )}
    </div>
  );
}
