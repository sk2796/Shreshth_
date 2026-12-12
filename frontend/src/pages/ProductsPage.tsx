import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { Plus } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type { PageResponse, ProductDto, SkuDto, TaxRateDto, UnitDto } from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

const productSchema = z.object({
  code: z.string().min(1).max(40),
  name: z.string().min(1).max(180),
  category: z.enum(['RAW_WHEAT', 'RAW_DAL', 'RAW_SPICE', 'PACKAGING_MATERIAL', 'BULK_FLOUR', 'RETAIL_PACK', 'BYPRODUCT_BRAN']),
  hsnCode: z.string().min(2).max(12),
  taxRateId: z.string().uuid('Select tax rate'),
  baseUnitId: z.string().uuid('Select unit'),
  description: z.string().max(400).optional(),
  active: z.boolean(),
});

const skuSchema = z.object({
  productId: z.string().uuid('Select product'),
  unitId: z.string().uuid('Select unit'),
  code: z.string().min(1).max(50),
  name: z.string().min(1).max(180),
  packWeightKg: z.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  mrp: z.string().regex(/^\d+(\.\d{1,2})?$/, 'Up to 2 decimals'),
  defaultSellingPrice: z.string().regex(/^\d+(\.\d{1,2})?$/, 'Up to 2 decimals'),
  reorderLevelQty: z.string().regex(/^\d+(\.\d{1,3})?$/, 'Up to 3 decimals'),
  barcode: z.string().max(64).optional(),
  active: z.boolean(),
  sellable: z.boolean(),
});

type ProductForm = z.infer<typeof productSchema>;
type SkuForm = z.infer<typeof skuSchema>;

export function ProductsPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'PRODUCTION', 'SALES');
  const qc = useQueryClient();
  const [tab, setTab] = useState<'skus' | 'products'>('skus');
  const [skuModal, setSkuModal] = useState(false);
  const [prodModal, setProdModal] = useState(false);
  const [editingProd, setEditingProd] = useState<ProductDto | null>(null);
  const [editingSku, setEditingSku] = useState<SkuDto | null>(null);
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const productsQuery = useQuery({
    queryKey: ['products'],
    queryFn: () => apiFetch<PageResponse<ProductDto>>('/masters/products?size=100'),
  });
  const skusQuery = useQuery({
    queryKey: ['skus'],
    queryFn: () => apiFetch<PageResponse<SkuDto>>('/masters/skus?size=100'),
  });
  const unitsQuery = useQuery({
    queryKey: ['units'],
    queryFn: () => apiFetch<PageResponse<UnitDto>>('/masters/units?size=100'),
  });
  const taxQuery = useQuery({
    queryKey: ['tax-rates'],
    queryFn: () => apiFetch<PageResponse<TaxRateDto>>('/masters/tax-rates?size=100'),
  });

  const prodForm = useForm<ProductForm>({ resolver: zodResolver(productSchema) });
  const skuForm = useForm<SkuForm>({ resolver: zodResolver(skuSchema) });

  const saveProduct = useMutation({
    mutationFn: (v: ProductForm) =>
      editingProd
        ? apiFetch<ProductDto>(`/masters/products/${editingProd.id}`, { method: 'PUT', body: JSON.stringify(v) })
        : apiFetch<ProductDto>('/masters/products', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['products'] });
      setProdModal(false);
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Save failed'),
  });

  const saveSku = useMutation({
    mutationFn: (v: SkuForm) =>
      editingSku
        ? apiFetch<SkuDto>(`/masters/skus/${editingSku.id}`, { method: 'PUT', body: JSON.stringify(v) })
        : apiFetch<SkuDto>('/masters/skus', { method: 'POST', body: JSON.stringify(v) }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['skus'] });
      setSkuModal(false);
    },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Save failed'),
  });

  const skuColumns: ColumnDef<SkuDto>[] = [
    { key: 'code', header: 'SKU Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'SKU Name', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'product', header: 'Product', render: (r) => r.productName },
    { key: 'wt', header: 'Pack Weight (kg)', align: 'right', render: (r) => r.packWeightKg },
    { key: 'mrp', header: 'MRP (₹)', align: 'right', render: (r) => r.mrp },
    { key: 'price', header: 'Selling (₹)', align: 'right', render: (r) => r.defaultSellingPrice },
    { key: 'reorder', header: 'Reorder Level', align: 'right', render: (r) => r.reorderLevelQty },
    {
      key: 'sellable',
      header: 'Sellable',
      render: (r) => (
        <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${r.sellable ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950/60 dark:text-emerald-300' : 'bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300'}`}>
          {r.sellable ? 'Yes' : 'No'}
        </span>
      ),
    },
    ...(canEdit
      ? [{
          key: 'actions',
          header: 'Actions',
          align: 'right' as const,
          render: (r: SkuDto) => (
            <button
              type="button"
              onClick={() => {
                setEditingSku(r);
                setErrMsg(null);
                skuForm.reset({
                  productId: r.productId, unitId: r.unitId, code: r.code, name: r.name,
                  packWeightKg: r.packWeightKg, mrp: r.mrp, defaultSellingPrice: r.defaultSellingPrice,
                  reorderLevelQty: r.reorderLevelQty, barcode: r.barcode ?? '', active: r.active, sellable: r.sellable,
                });
                setSkuModal(true);
              }}
              className="rounded border border-[var(--border)] px-2.5 py-1 text-xs font-medium"
            >
              Edit
            </button>
          ),
        }]
      : []),
  ];

  const prodColumns: ColumnDef<ProductDto>[] = [
    { key: 'code', header: 'Code', render: (r) => <span className="font-mono text-xs font-medium">{r.code}</span> },
    { key: 'name', header: 'Product Name', render: (r) => <span className="font-medium">{r.name}</span> },
    { key: 'cat', header: 'Category', render: (r) => r.category },
    { key: 'hsn', header: 'HSN', render: (r) => r.hsnCode },
    { key: 'tax', header: 'GST Slab', render: (r) => r.taxRateCode },
    ...(canEdit
      ? [{
          key: 'actions',
          header: 'Actions',
          align: 'right' as const,
          render: (r: ProductDto) => (
            <button
              type="button"
              onClick={() => {
                setEditingProd(r);
                setErrMsg(null);
                prodForm.reset({
                  code: r.code, name: r.name, category: r.category, hsnCode: r.hsnCode,
                  taxRateId: r.taxRateId, baseUnitId: r.baseUnitId, description: r.description ?? '', active: r.active,
                });
                setProdModal(true);
              }}
              className="rounded border border-[var(--border)] px-2.5 py-1 text-xs font-medium"
            >
              Edit
            </button>
          ),
        }]
      : []),
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-semibold">Products &amp; SKUs</h1>
          <p className="text-xs text-[var(--text-muted)]">Wheat, bulk flour, 5 kg / 10 kg retail packs, and bran</p>
        </div>
        {canEdit && (
          <div className="flex gap-2">
            <button
              type="button"
              onClick={() => {
                setEditingProd(null);
                setErrMsg(null);
                prodForm.reset({
                  code: '', name: '', category: 'RETAIL_PACK', hsnCode: '1101',
                  taxRateId: taxQuery.data?.content[0]?.id ?? '',
                  baseUnitId: unitsQuery.data?.content[0]?.id ?? '',
                  description: '', active: true,
                });
                setProdModal(true);
              }}
              className="inline-flex items-center gap-1 rounded-md border border-[var(--border)] bg-[var(--surface)] px-3 py-2 text-xs font-medium"
            >
              <Plus className="h-3.5 w-3.5" aria-hidden="true" /> Product
            </button>
            <button
              type="button"
              onClick={() => {
                setEditingSku(null);
                setErrMsg(null);
                skuForm.reset({
                  productId: productsQuery.data?.content[0]?.id ?? '',
                  unitId: unitsQuery.data?.content[0]?.id ?? '',
                  code: '', name: '', packWeightKg: '5.000', mrp: '0.00',
                  defaultSellingPrice: '0.00', reorderLevelQty: '50.000', barcode: '', active: true, sellable: true,
                });
                setSkuModal(true);
              }}
              className="inline-flex items-center gap-1 rounded-md bg-[var(--accent)] px-3 py-2 text-xs font-medium text-[var(--accent-fg)]"
            >
              <Plus className="h-3.5 w-3.5" aria-hidden="true" /> SKU
            </button>
          </div>
        )}
      </div>

      <div role="tablist" aria-label="Catalog views" className="inline-flex rounded-lg border border-[var(--border)] bg-[var(--surface-muted)] p-0.5 text-xs">
        <button role="tab" type="button" aria-selected={tab === 'skus'} onClick={() => setTab('skus')} className={`rounded-md px-3 py-1.5 font-medium ${tab === 'skus' ? 'bg-[var(--surface)] text-[var(--text)]' : 'text-[var(--text-muted)]'}`}>
          SKUs ({skusQuery.data?.totalElements ?? 0})
        </button>
        <button role="tab" type="button" aria-selected={tab === 'products'} onClick={() => setTab('products')} className={`rounded-md px-3 py-1.5 font-medium ${tab === 'products' ? 'bg-[var(--surface)] text-[var(--text)]' : 'text-[var(--text-muted)]'}`}>
          Products ({productsQuery.data?.totalElements ?? 0})
        </button>
      </div>

      {tab === 'skus' ? (
        <DataTable caption="SKUs catalog" rows={skusQuery.data?.content ?? []} columns={skuColumns} rowKey={(r) => r.id} isLoading={skusQuery.isLoading} />
      ) : (
        <DataTable caption="Products catalog" rows={productsQuery.data?.content ?? []} columns={prodColumns} rowKey={(r) => r.id} isLoading={productsQuery.isLoading} />
      )}

      <ModalDialog open={prodModal} onClose={() => setProdModal(false)} title={editingProd ? 'Edit Product' : 'New Product'}>
        <form onSubmit={prodForm.handleSubmit((v) => saveProduct.mutate(v))} className="space-y-3" noValidate>
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Code" required error={prodForm.formState.errors.code?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...prodForm.register('code')} />}</FormField>
            <FormField label="Name" required error={prodForm.formState.errors.name?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...prodForm.register('name')} />}</FormField>
            <FormField label="Category" required error={prodForm.formState.errors.category?.message}>
              {(id, db) => (
                <SelectInput id={id} aria-describedby={db} {...prodForm.register('category')}>
                  <option value="RAW_WHEAT">RAW_WHEAT</option>
                  <option value="RAW_DAL">RAW_DAL</option>
                  <option value="RAW_SPICE">RAW_SPICE</option>
                  <option value="PACKAGING_MATERIAL">PACKAGING_MATERIAL</option>
                  <option value="BULK_FLOUR">BULK_FLOUR</option>
                  <option value="RETAIL_PACK">RETAIL_PACK</option>
                  <option value="BYPRODUCT_BRAN">BYPRODUCT_BRAN</option>
                </SelectInput>
              )}
            </FormField>
            <FormField label="HSN Code" required error={prodForm.formState.errors.hsnCode?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...prodForm.register('hsnCode')} />}</FormField>
            <FormField label="GST Tax Rate" required error={prodForm.formState.errors.taxRateId?.message}>
              {(id, db) => (
                <SelectInput id={id} aria-describedby={db} {...prodForm.register('taxRateId')}>
                  {(taxQuery.data?.content ?? []).map((t) => <option key={t.id} value={t.id}>{t.code} ({t.igstPercent}%)</option>)}
                </SelectInput>
              )}
            </FormField>
            <FormField label="Base Unit" required error={prodForm.formState.errors.baseUnitId?.message}>
              {(id, db) => (
                <SelectInput id={id} aria-describedby={db} {...prodForm.register('baseUnitId')}>
                  {(unitsQuery.data?.content ?? []).map((u) => <option key={u.id} value={u.id}>{u.code} — {u.name}</option>)}
                </SelectInput>
              )}
            </FormField>
          </div>
          <label className="flex items-center gap-2 text-xs font-medium"><input type="checkbox" {...prodForm.register('active')} /> Active</label>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setProdModal(false)} className="rounded-md border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button>
            <button type="submit" className="rounded-md bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Save Product</button>
          </div>
        </form>
      </ModalDialog>

      <ModalDialog open={skuModal} onClose={() => setSkuModal(false)} title={editingSku ? 'Edit SKU' : 'New SKU'}>
        <form onSubmit={skuForm.handleSubmit((v) => saveSku.mutate(v))} className="space-y-3" noValidate>
          {errMsg && <div role="alert" className="rounded bg-[var(--danger)]/10 p-2 text-xs text-[var(--danger)]">{errMsg}</div>}
          <div className="grid gap-3 sm:grid-cols-2">
            <FormField label="Product" required error={skuForm.formState.errors.productId?.message}>
              {(id, db) => (
                <SelectInput id={id} aria-describedby={db} {...skuForm.register('productId')}>
                  {(productsQuery.data?.content ?? []).map((p) => <option key={p.id} value={p.id}>{p.code} — {p.name}</option>)}
                </SelectInput>
              )}
            </FormField>
            <FormField label="Pack Unit" required error={skuForm.formState.errors.unitId?.message}>
              {(id, db) => (
                <SelectInput id={id} aria-describedby={db} {...skuForm.register('unitId')}>
                  {(unitsQuery.data?.content ?? []).map((u) => <option key={u.id} value={u.id}>{u.code} ({u.conversionToKg} kg)</option>)}
                </SelectInput>
              )}
            </FormField>
            <FormField label="SKU Code" required error={skuForm.formState.errors.code?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...skuForm.register('code')} />}</FormField>
            <FormField label="SKU Name" required error={skuForm.formState.errors.name?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...skuForm.register('name')} />}</FormField>
            <FormField label="Pack Weight (kg)" required error={skuForm.formState.errors.packWeightKg?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...skuForm.register('packWeightKg')} />}</FormField>
            <FormField label="MRP (₹)" required error={skuForm.formState.errors.mrp?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...skuForm.register('mrp')} />}</FormField>
            <FormField label="Default Selling Price (₹)" required error={skuForm.formState.errors.defaultSellingPrice?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...skuForm.register('defaultSellingPrice')} />}</FormField>
            <FormField label="Reorder Level Qty" required error={skuForm.formState.errors.reorderLevelQty?.message}>{(id, db) => <TextInput id={id} aria-describedby={db} {...skuForm.register('reorderLevelQty')} />}</FormField>
          </div>
          <div className="flex flex-wrap gap-4">
            <label className="flex items-center gap-2 text-xs font-medium"><input type="checkbox" {...skuForm.register('active')} /> Active</label>
            <label className="flex items-center gap-2 text-xs font-medium"><input type="checkbox" {...skuForm.register('sellable')} /> Sellable to Customers</label>
          </div>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setSkuModal(false)} className="rounded-md border border-[var(--border)] px-3 py-1.5 text-xs">Cancel</button>
            <button type="submit" className="rounded-md bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]">Save SKU</button>
          </div>
        </form>
      </ModalDialog>
    </div>
  );
}
