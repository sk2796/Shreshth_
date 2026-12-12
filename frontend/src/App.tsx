import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './lib/auth';
import { AppShell } from './components/AppShell';
import { LoginPage } from './pages/LoginPage';
import { OverviewPage } from './pages/OverviewPage';
import { FarmersPage } from './pages/FarmersPage';
import { CustomersPage } from './pages/CustomersPage';
import { ProductsPage } from './pages/ProductsPage';
import { BomsPage } from './pages/BomsPage';
import { WarehousesPage } from './pages/WarehousesPage';
import { UnitsPage } from './pages/UnitsPage';
import { TaxRatesPage } from './pages/TaxRatesPage';
import { PriceListsPage } from './pages/PriceListsPage';
import { ProcurementPage } from './pages/ProcurementPage';
import { InventoryPage } from './pages/InventoryPage';
import { ProductionPage } from './pages/ProductionPage';
import { JobWorkPage } from './pages/JobWorkPage';
import { PackingPage } from './pages/PackingPage';
import { PackagingJobWorkPage } from './pages/PackagingJobWorkPage';
import { FinishedGoodsPage } from './pages/FinishedGoodsPage';
import { SalesPage } from './pages/SalesPage';
import { ReceivablesPage } from './pages/ReceivablesPage';
import { ReportsPage } from './pages/ReportsPage';
import { CrmPage } from './pages/CrmPage';
import { PayablesPage } from './pages/PayablesPage';
import { AccountingPage } from './pages/AccountingPage';
import { ApprovalsPage } from './pages/ApprovalsPage';
import { TenantSettingsPage } from './pages/TenantSettingsPage';
import { BackupSyncPage } from './pages/BackupSyncPage';
import { UsersPage } from './pages/UsersPage';
import { AuditLogPage } from './pages/AuditLogPage';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 20_000,
      retry: 1,
    },
  },
});

function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const { isAuthenticated } = useAuth();
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  return <>{children}</>;
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route
              path="/"
              element={
                <ProtectedRoute>
                  <AppShell />
                </ProtectedRoute>
              }
            >
              <Route index element={<OverviewPage />} />
              <Route path="procurement" element={<ProcurementPage />} />
              <Route path="inventory" element={<InventoryPage />} />
              <Route path="production" element={<ProductionPage />} />
              <Route path="jobwork" element={<JobWorkPage />} />
              <Route path="packing" element={<PackingPage />} />
              <Route path="packaging-jobwork" element={<PackagingJobWorkPage />} />
              <Route path="finished-goods" element={<FinishedGoodsPage />} />
              <Route path="sales" element={<SalesPage />} />
              <Route path="receivables" element={<ReceivablesPage />} />
              <Route path="reports" element={<ReportsPage />} />
              <Route path="crm" element={<CrmPage />} />
              <Route path="payables" element={<PayablesPage />} />
              <Route path="accounting" element={<AccountingPage />} />
              <Route path="approvals" element={<ApprovalsPage />} />
              <Route path="masters/farmers" element={<FarmersPage />} />
              <Route path="masters/customers" element={<CustomersPage />} />
              <Route path="masters/products" element={<ProductsPage />} />
              <Route path="masters/boms" element={<BomsPage />} />
              <Route path="masters/warehouses" element={<WarehousesPage />} />
              <Route path="masters/units" element={<UnitsPage />} />
              <Route path="masters/tax-rates" element={<TaxRatesPage />} />
              <Route path="masters/price-lists" element={<PriceListsPage />} />
              <Route path="settings/tenant" element={<TenantSettingsPage />} />
              <Route path="settings/backup-sync" element={<BackupSyncPage />} />
              <Route path="settings/users" element={<UsersPage />} />
              <Route path="audit" element={<AuditLogPage />} />
            </Route>
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
}

export default App;
