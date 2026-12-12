import { useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  BookOpen,
  Boxes,
  Building2,
  CheckSquare,
  ClipboardList,
  CreditCard,
  Factory,
  Layers,
  LogOut,
  Menu,
  Package,
  Scale,
  Settings,
  ShieldCheck,
  ShoppingCart,
  Tags,
  Truck,
  Users,
  Warehouse,
  Wheat,
  X,
} from 'lucide-react';
import { useAuth } from '../lib/auth';
import { ThemeSelector } from '../lib/theme';

const OPERATIONS_ITEMS = [
  { to: '/', label: 'Overview', icon: Factory, end: true },
  { to: '/procurement', label: 'Purchase & GRN', icon: ShoppingCart },
  { to: '/inventory', label: 'Inventory & Ledger', icon: Boxes },
  { to: '/production', label: 'Production (In-House)', icon: Factory },
  { to: '/jobwork', label: 'Job Work (Outsourced)', icon: Truck },
  { to: '/packing', label: 'Packing (In-House)', icon: Package },
  { to: '/packaging-jobwork', label: 'Packing Job-Work', icon: Truck },
  { to: '/finished-goods', label: 'Finished Goods FG', icon: Boxes },
  { to: '/sales', label: 'Sales & GST Billing', icon: ShoppingCart },
  { to: '/receivables', label: 'Receivables & Ageing', icon: CreditCard },
  { to: '/reports', label: 'MIS Reports & Import', icon: ClipboardList },
  { to: '/crm', label: 'CRM & Pipeline', icon: Users },
  { to: '/payables', label: 'Payables & Vendors', icon: CreditCard },
  { to: '/accounting', label: 'Accounts & GL', icon: BookOpen },
];

const MASTER_ITEMS = [
  { to: '/masters/farmers', label: 'Vendors & Farmers', icon: Wheat },
  { to: '/masters/customers', label: 'Customers', icon: Truck },
  { to: '/masters/products', label: 'Products & SKUs', icon: Package },
  { to: '/masters/boms', label: 'Recipes & BOMs', icon: Layers },
  { to: '/masters/warehouses', label: 'Warehouses', icon: Warehouse },
  { to: '/masters/units', label: 'Units', icon: Scale },
  { to: '/masters/tax-rates', label: 'GST Tax Rates', icon: ShieldCheck },
  { to: '/masters/price-lists', label: 'Price Lists', icon: Tags },
];

export function AppShell() {
  const { user, logout, hasAnyRole } = useAuth();
  const navigate = useNavigate();
  const [mobileNavOpen, setMobileNavOpen] = useState(false);

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const linkClass = ({ isActive }: { isActive: boolean }) =>
    `flex items-center gap-2.5 rounded-lg px-3 py-1.5 text-sm font-medium transition ${
      isActive
        ? 'bg-[var(--accent)] text-[var(--accent-fg)]'
        : 'text-[var(--text)] hover:bg-[var(--surface-muted)]'
    }`;

  const navContent = (
    <nav aria-label="Primary" className="flex flex-1 flex-col gap-1 overflow-y-auto p-3">
      <p className="px-3 py-1 text-[11px] font-semibold tracking-wider text-[var(--text-muted)] uppercase">
        Operations &amp; Finance
      </p>
      <ul className="space-y-0.5">
        {OPERATIONS_ITEMS.map(({ to, label, icon: Icon, end }) => (
          <li key={to}>
            <NavLink to={to} end={end} onClick={() => setMobileNavOpen(false)} className={linkClass}>
              <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{label}</span>
            </NavLink>
          </li>
        ))}
      </ul>

      <p className="mt-3 px-3 py-1 text-[11px] font-semibold tracking-wider text-[var(--text-muted)] uppercase">
        Masters
      </p>
      <ul className="space-y-0.5">
        {MASTER_ITEMS.map(({ to, label, icon: Icon }) => (
          <li key={to}>
            <NavLink to={to} onClick={() => setMobileNavOpen(false)} className={linkClass}>
              <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{label}</span>
            </NavLink>
          </li>
        ))}
      </ul>

      <p className="mt-3 px-3 py-1 text-[11px] font-semibold tracking-wider text-[var(--text-muted)] uppercase">
        Administration
      </p>
      <ul className="space-y-0.5">
        <li>
          <NavLink to="/settings/tenant" onClick={() => setMobileNavOpen(false)} className={linkClass}>
            <Settings className="h-4 w-4 shrink-0" aria-hidden="true" />
            <span>Tenant Settings</span>
          </NavLink>
        </li>
        {hasAnyRole('ADMIN') && (
          <li>
            <NavLink to="/settings/backup-sync" onClick={() => setMobileNavOpen(false)} className={linkClass}>
              <Settings className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Backup &amp; Cloud Sync</span>
            </NavLink>
          </li>
        )}
        {hasAnyRole('ADMIN', 'ACCOUNTS', 'VIEWER') && (
          <li>
            <NavLink to="/approvals" onClick={() => setMobileNavOpen(false)} className={linkClass}>
              <CheckSquare className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Approvals</span>
            </NavLink>
          </li>
        )}
        {hasAnyRole('ADMIN') && (
          <li>
            <NavLink to="/settings/users" onClick={() => setMobileNavOpen(false)} className={linkClass}>
              <Users className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Users &amp; Roles</span>
            </NavLink>
          </li>
        )}
        {hasAnyRole('ADMIN', 'ACCOUNTS') && (
          <li>
            <NavLink to="/audit" onClick={() => setMobileNavOpen(false)} className={linkClass}>
              <ClipboardList className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Audit Log</span>
            </NavLink>
          </li>
        )}
      </ul>
    </nav>
  );

  return (
    <div className="flex min-h-screen flex-col bg-[var(--bg)] text-[var(--text)]">
      <a href="#main-content" className="skip-link visually-hidden rounded bg-[var(--accent)] px-3 py-2 text-sm text-[var(--accent-fg)]">
        Skip to main content
      </a>

      <header className="sticky top-0 z-20 flex h-14 items-center justify-between border-b border-[var(--border)] bg-[var(--surface)] px-4">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => setMobileNavOpen((v) => !v)}
            aria-label={mobileNavOpen ? 'Close navigation menu' : 'Open navigation menu'}
            aria-expanded={mobileNavOpen}
            className="inline-flex h-9 w-9 items-center justify-center rounded-md border border-[var(--border)] md:hidden"
          >
            {mobileNavOpen ? <X className="h-4 w-4" aria-hidden="true" /> : <Menu className="h-4 w-4" aria-hidden="true" />}
          </button>
          <Link to="/" className="flex items-center gap-2 font-semibold tracking-tight">
            <span className="inline-flex h-8 w-8 items-center justify-center rounded-lg bg-[var(--accent)] text-[var(--accent-fg)]">
              <Wheat className="h-4 w-4" aria-hidden="true" />
            </span>
            <span className="text-sm sm:text-base">Shreshth Agro ERP</span>
          </Link>
        </div>

        <div className="flex items-center gap-3">
          <div className="hidden items-center gap-1.5 rounded-full border border-[var(--border)] bg-[var(--surface-muted)] px-3 py-1 text-xs sm:inline-flex">
            <Building2 className="h-3.5 w-3.5 text-[var(--accent)]" aria-hidden="true" />
            <span className="font-medium">{user?.tenantName}</span>
            <span className="text-[var(--text-muted)]">({user?.tenantCode})</span>
          </div>
          <div className="hidden sm:block">
            <ThemeSelector />
          </div>
          <div className="flex items-center gap-2 text-xs">
            <div className="hidden text-right md:block">
              <div className="font-medium">{user?.fullName}</div>
              <div className="text-[var(--text-muted)]">{user?.role}</div>
            </div>
            <button
              type="button"
              onClick={handleLogout}
              className="inline-flex items-center gap-1.5 rounded-md border border-[var(--border)] bg-[var(--surface)] px-2.5 py-1.5 text-xs font-medium hover:bg-[var(--surface-muted)]"
            >
              <LogOut className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Sign out</span>
            </button>
          </div>
        </div>
      </header>

      <div className="flex flex-1">
        <aside className="hidden w-64 shrink-0 border-r border-[var(--border)] bg-[var(--surface)] md:flex md:flex-col">
          {navContent}
        </aside>

        {mobileNavOpen && (
          <aside className="fixed inset-x-0 top-14 bottom-0 z-30 flex flex-col border-t border-[var(--border)] bg-[var(--surface)] md:hidden">
            {navContent}
            <div className="border-t border-[var(--border)] p-4">
              <ThemeSelector />
            </div>
          </aside>
        )}

        <main id="main-content" tabIndex={-1} className="flex-1 p-4 sm:p-6">
          <div className="mx-auto max-w-7xl">
            <Outlet />
          </div>
        </main>
      </div>
    </div>
  );
}
