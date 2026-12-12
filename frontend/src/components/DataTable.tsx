import { useId, useMemo, useState, type ReactNode } from 'react';
import { ChevronLeft, ChevronRight, Search } from 'lucide-react';

export interface ColumnDef<T> {
  key: string;
  header: string;
  render: (row: T) => ReactNode;
  align?: 'left' | 'right';
}

interface DataTableProps<T> {
  caption: string;
  rows: T[];
  columns: ColumnDef<T>[];
  rowKey: (row: T) => string;
  isLoading?: boolean;
  emptyMessage?: string;
  page?: number;
  totalPages?: number;
  totalElements?: number;
  onPageChange?: (nextPage: number) => void;
  searchable?: boolean;
  searchPlaceholder?: string;
}

function matchesSearch(obj: unknown, term: string): boolean {
  if (obj === null || obj === undefined) return false;
  if (typeof obj === 'string' || typeof obj === 'number' || typeof obj === 'boolean') {
    return String(obj).toLowerCase().includes(term);
  }
  if (Array.isArray(obj)) {
    return obj.some((item) => matchesSearch(item, term));
  }
  if (typeof obj === 'object') {
    return Object.values(obj as Record<string, unknown>).some((val) => matchesSearch(val, term));
  }
  return false;
}

export function DataTable<T>({
  caption,
  rows,
  columns,
  rowKey,
  isLoading,
  emptyMessage = 'No records found.',
  page = 0,
  totalPages = 1,
  totalElements,
  onPageChange,
  searchable = true,
  searchPlaceholder,
}: DataTableProps<T>) {
  const captionId = useId();
  const [search, setSearch] = useState('');

  const filteredRows = useMemo(() => {
    const term = search.trim().toLowerCase();
    if (!term) return rows;
    return rows.filter((row) => matchesSearch(row, term));
  }, [rows, search]);

  return (
    <div className="space-y-2">
      {searchable && (
        <div className="flex items-center justify-between gap-2">
          <div className="relative w-full max-w-xs">
            <Search className="pointer-events-none absolute left-2.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]" aria-hidden="true" />
            <input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder={searchPlaceholder ?? `Search ${caption.toLowerCase()}...`}
              aria-label={`Search ${caption}`}
              className="w-full rounded-lg border border-[var(--border-color)] bg-[var(--bg-surface)] py-1.5 pl-8 pr-3 text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:ring-2 focus:ring-amber-600/40"
            />
          </div>
          {search.trim() && (
            <span className="text-xs text-[var(--text-muted)]">
              {filteredRows.length} of {rows.length} shown
            </span>
          )}
        </div>
      )}
      <div tabIndex={0} role="region" aria-labelledby={captionId} className="table-wrapper">
        <table className="erp-table">
          <caption id={captionId} className="visually-hidden">
            {caption}
          </caption>
          <thead>
            <tr>
              {columns.map((col) => (
                <th
                  key={col.key}
                  scope="col"
                  className={col.align === 'right' ? 'text-right' : undefined}
                >
                  {col.header}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {isLoading ? (
              <tr>
                <td colSpan={columns.length} className="py-8 text-center text-[var(--text-muted)]">
                  Loading records...
                </td>
              </tr>
            ) : filteredRows.length === 0 ? (
              <tr>
                <td colSpan={columns.length} className="py-8 text-center text-[var(--text-muted)]">
                  {emptyMessage}
                </td>
              </tr>
            ) : (
              filteredRows.map((row) => (
                <tr key={rowKey(row)}>
                  {columns.map((col) => (
                    <td
                      key={col.key}
                      data-label={col.header}
                      className={col.align === 'right' ? 'text-right tabular-nums' : undefined}
                    >
                      {col.render(row)}
                    </td>
                  ))}
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>

      {onPageChange && totalPages > 0 && (
        <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-[var(--text-muted)]">
          <span>
            Page {page + 1} of {Math.max(1, totalPages)}
            {typeof totalElements === 'number' ? ` (${totalElements} total)` : ''}
          </span>
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              disabled={page <= 0}
              onClick={() => onPageChange(page - 1)}
              className="inline-flex items-center gap-1 rounded-md border border-[var(--border)] bg-[var(--surface)] px-2.5 py-1.5 font-medium text-[var(--text)] disabled:opacity-40"
            >
              <ChevronLeft className="h-3.5 w-3.5" aria-hidden="true" />
              Prev
            </button>
            <button
              type="button"
              disabled={page + 1 >= totalPages}
              onClick={() => onPageChange(page + 1)}
              className="inline-flex items-center gap-1 rounded-md border border-[var(--border)] bg-[var(--surface)] px-2.5 py-1.5 font-medium text-[var(--text)] disabled:opacity-40"
            >
              Next
              <ChevronRight className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
