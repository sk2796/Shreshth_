import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { CalendarClock, MessageSquarePlus, Plus, UserCheck } from 'lucide-react';
import { apiFetch, ApiError } from '../lib/api';
import { useAuth } from '../lib/auth';
import type {
  CrmFollowUpDto,
  CrmInteractionDto,
  CrmLeadDto,
  Customer360Dto,
  CustomerDto,
  LeadStage,
  PageResponse,
} from '../types/erp';
import { DataTable, type ColumnDef } from '../components/DataTable';
import { ModalDialog } from '../components/ModalDialog';
import { FormField, SelectInput, TextInput } from '../components/FormControls';

const STAGES: LeadStage[] = ['NEW', 'CONTACTED', 'QUALIFIED', 'PROPOSAL_SENT', 'WON', 'LOST'];

export function CrmPage() {
  const { hasAnyRole } = useAuth();
  const canEdit = hasAnyRole('ADMIN', 'SALES', 'ACCOUNTS');
  const qc = useQueryClient();
  const [tab, setTab] = useState<'pipeline' | 'followups' | 'interactions' | 'customer360'>('pipeline');
  const [leadOpen, setLeadOpen] = useState(false);
  const [intOpen, setIntOpen] = useState(false);
  const [convertLead, setConvertLead] = useState<CrmLeadDto | null>(null);
  const [custId, setCustId] = useState('');
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const leadsQuery = useQuery({ queryKey: ['crm-leads'], queryFn: () => apiFetch<PageResponse<CrmLeadDto>>('/crm/leads?size=100') });
  const followUpsQuery = useQuery({ queryKey: ['crm-followups'], queryFn: () => apiFetch<CrmFollowUpDto[]>('/crm/follow-ups') });
  const intQuery = useQuery({ queryKey: ['crm-interactions'], queryFn: () => apiFetch<PageResponse<CrmInteractionDto>>('/crm/interactions?size=50') });
  const customersQuery = useQuery({ queryKey: ['cust-all'], queryFn: () => apiFetch<PageResponse<CustomerDto>>('/masters/customers?size=100') });

  const activeCustId = custId || customersQuery.data?.content[0]?.id || '';
  const cust360Query = useQuery({
    queryKey: ['crm-360', activeCustId],
    queryFn: () => apiFetch<Customer360Dto>(`/crm/customers/${activeCustId}/360`),
    enabled: Boolean(activeCustId) && tab === 'customer360',
  });

  const leadForm = useForm({
    defaultValues: {
      companyName: '', contactPerson: '', phone: '', email: '', city: '', territory: '',
      source: 'FIELD_VISIT', expectedMonthlyKg: '1500.000', expectedMonthlyValue: '75000.00',
      nextFollowUpDate: new Date().toISOString().slice(0, 10), notes: '',
    },
  });
  const intForm = useForm({
    defaultValues: {
      leadId: '', customerId: '', interactionType: 'CALL',
      interactionDate: new Date().toISOString().slice(0, 10),
      summary: '', outcome: '', nextFollowUpDate: '',
    },
  });
  const convertForm = useForm({
    defaultValues: { customerCode: '', customerCategory: 'WHOLESALE', creditLimit: '150000.00', paymentTermsDays: '15' },
  });

  const refreshCrm = () => {
    qc.invalidateQueries({ queryKey: ['crm-leads'] });
    qc.invalidateQueries({ queryKey: ['crm-followups'] });
    qc.invalidateQueries({ queryKey: ['crm-interactions'] });
    qc.invalidateQueries({ queryKey: ['crm-360'] });
    qc.invalidateQueries({ queryKey: ['cust-all'] });
  };

  const createLeadMut = useMutation({
    mutationFn: (v: any) => apiFetch('/crm/leads', {
      method: 'POST',
      body: JSON.stringify({ ...v, email: v.email || null, nextFollowUpDate: v.nextFollowUpDate || null }),
    }),
    onSuccess: () => { refreshCrm(); setLeadOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to create lead'),
  });

  const stageMut = useMutation({
    mutationFn: ({ id, stage }: { id: string; stage: LeadStage }) =>
      apiFetch(`/crm/leads/${id}/stage`, { method: 'POST', body: JSON.stringify({ stage }) }),
    onSuccess: refreshCrm,
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Stage update failed'),
  });

  const convertMut = useMutation({
    mutationFn: (v: any) => apiFetch(`/crm/leads/${convertLead!.id}/convert`, {
      method: 'POST',
      body: JSON.stringify({
        customerCode: v.customerCode || null,
        customerCategory: v.customerCategory,
        creditLimit: v.creditLimit,
        paymentTermsDays: Number(v.paymentTermsDays),
      }),
    }),
    onSuccess: () => { refreshCrm(); setConvertLead(null); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Conversion failed'),
  });

  const intMut = useMutation({
    mutationFn: (v: any) => apiFetch('/crm/interactions', {
      method: 'POST',
      body: JSON.stringify({
        ...v,
        leadId: v.leadId || null,
        customerId: v.customerId || null,
        nextFollowUpDate: v.nextFollowUpDate || null,
      }),
    }),
    onSuccess: () => { refreshCrm(); setIntOpen(false); },
    onError: (e) => setErrMsg(e instanceof ApiError ? e.message : 'Failed to log interaction'),
  });

  const leads = leadsQuery.data?.content ?? [];
  const customers = customersQuery.data?.content ?? [];

  const followCols: ColumnDef<CrmFollowUpDto>[] = [
    { key: 'type', header: 'Type', render: (r) => r.targetType },
    { key: 'name', header: 'Lead / Customer', render: (r) => r.targetName },
    { key: 'phone', header: 'Phone', render: (r) => r.phone },
    { key: 'stage', header: 'Stage / Category', render: (r) => r.stageOrCategory },
    {
      key: 'date', header: 'Follow-Up Date',
      render: (r) => (
        <span className={`font-mono font-medium ${r.overdue ? 'text-[var(--danger)]' : ''}`}>
          {r.followUpDate} {r.overdue ? '(OVERDUE)' : ''}
        </span>
      ),
    },
    { key: 'note', header: 'Context', render: (r) => r.contextNote },
  ];

  const intCols: ColumnDef<CrmInteractionDto>[] = [
    { key: 'date', header: 'Date', render: (r) => r.interactionDate },
    { key: 'type', header: 'Channel', render: (r) => r.interactionType },
    { key: 'target', header: 'Lead / Customer', render: (r) => r.customerName || r.leadCode || '—' },
    { key: 'summary', header: 'Summary', render: (r) => r.summary },
    { key: 'outcome', header: 'Outcome', render: (r) => r.outcome ?? '—' },
    { key: 'next', header: 'Next Follow-Up', render: (r) => r.nextFollowUpDate ?? '—' },
    { key: 'by', header: 'Owner', render: (r) => r.loggedBy },
  ];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-lg font-semibold">CRM — Leads Pipeline, Follow-Ups &amp; Customer 360</h1>
          <p className="text-xs text-[var(--text-muted)]">
            Manage distributor/retailer leads, move stages, convert won leads to Customers, track overdue follow-ups, and view full Customer 360 history.
          </p>
        </div>
        {canEdit && (
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              onClick={() => {
                setErrMsg(null);
                intForm.reset({ leadId: leads[0]?.id ?? '', customerId: '', interactionType: 'CALL', interactionDate: new Date().toISOString().slice(0, 10), summary: '', outcome: '', nextFollowUpDate: '' });
                setIntOpen(true);
              }}
              className="inline-flex items-center gap-1 rounded-lg border border-[var(--border)] px-3 py-1.5 text-xs font-medium"
            >
              <MessageSquarePlus className="h-3.5 w-3.5" /> Log Interaction
            </button>
            <button
              type="button"
              onClick={() => {
                setErrMsg(null);
                leadForm.reset({ companyName: '', contactPerson: '', phone: '', email: '', city: '', territory: '', source: 'FIELD_VISIT', expectedMonthlyKg: '1500.000', expectedMonthlyValue: '75000.00', nextFollowUpDate: new Date().toISOString().slice(0, 10), notes: '' });
                setLeadOpen(true);
              }}
              className="inline-flex items-center gap-1 rounded-lg bg-[var(--accent)] px-3 py-1.5 text-xs font-medium text-[var(--accent-fg)]"
            >
              <Plus className="h-3.5 w-3.5" /> New Lead
            </button>
          </div>
        )}
      </div>

      {errMsg && <p className="rounded-lg bg-[var(--danger)]/10 px-3 py-2 text-sm text-[var(--danger)]">{errMsg}</p>}

      <div className="flex flex-wrap gap-2 border-b border-[var(--border)] pb-2">
        {([
          ['pipeline', `Pipeline Board (${leads.length})`],
          ['followups', `Follow-Up Reminders (${(followUpsQuery.data ?? []).length})`],
          ['interactions', 'Interactions Log'],
          ['customer360', 'Customer 360°'],
        ] as const).map(([key, label]) => (
          <button key={key} type="button" onClick={() => setTab(key)} className={`rounded-lg px-3 py-1.5 text-sm font-medium ${tab === key ? 'bg-[var(--accent)] text-[var(--accent-fg)]' : 'bg-[var(--surface-muted)] text-[var(--text)]'}`}>
            {label}
          </button>
        ))}
      </div>

      {tab === 'pipeline' && (
        <div className="grid gap-3 md:grid-cols-3 xl:grid-cols-6">
          {STAGES.map((stage) => {
            const stageLeads = leads.filter((l) => l.stage === stage);
            return (
              <section key={stage} className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-3 space-y-2">
                <div className="flex items-center justify-between text-xs font-semibold">
                  <span>{stage.replace('_', ' ')}</span>
                  <span className="rounded bg-[var(--surface-muted)] px-1.5 py-0.5">{stageLeads.length}</span>
                </div>
                <div className="space-y-2">
                  {stageLeads.map((l) => (
                    <div key={l.id} className="rounded-lg border border-[var(--border)] bg-[var(--bg)] p-2.5 text-xs space-y-1.5">
                      <div className="font-semibold">{l.companyName}</div>
                      <div className="text-[var(--text-muted)]">{l.contactPerson} · {l.phone}</div>
                      <div className="font-mono text-[11px]">Est: {l.expectedMonthlyKg} kg · ₹{l.expectedMonthlyValue}</div>
                      {l.nextFollowUpDate && (
                        <div className="inline-flex items-center gap-1 text-[11px] text-[var(--text-muted)]">
                          <CalendarClock className="h-3 w-3" /> {l.nextFollowUpDate}
                        </div>
                      )}
                      {canEdit && (
                        <div className="flex flex-wrap items-center gap-1 pt-1">
                          <select
                            aria-label={`Stage for ${l.companyName}`}
                            value={l.stage}
                            onChange={(e) => stageMut.mutate({ id: l.id, stage: e.target.value as LeadStage })}
                            className="rounded border border-[var(--border)] bg-[var(--surface)] px-1.5 py-0.5 text-[11px]"
                          >
                            {STAGES.map((s) => <option key={s} value={s}>{s}</option>)}
                          </select>
                          {!l.convertedCustomerId && l.stage !== 'LOST' && (
                            <button
                              type="button"
                              onClick={() => {
                                setErrMsg(null);
                                convertForm.reset({ customerCode: '', customerCategory: 'WHOLESALE', creditLimit: '150000.00', paymentTermsDays: '15' });
                                setConvertLead(l);
                              }}
                              className="inline-flex items-center gap-0.5 rounded bg-emerald-600 px-1.5 py-0.5 text-[11px] text-white"
                            >
                              <UserCheck className="h-3 w-3" /> Convert
                            </button>
                          )}
                          {l.convertedCustomerCode && (
                            <span className="rounded bg-emerald-500/15 px-1.5 py-0.5 text-[10px] font-medium text-emerald-700 dark:text-emerald-300">
                              {l.convertedCustomerCode}
                            </span>
                          )}
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              </section>
            );
          })}
        </div>
      )}

      {tab === 'followups' && (
        <DataTable caption="Follow-up reminders" columns={followCols} rows={followUpsQuery.data ?? []} rowKey={(r) => `${r.targetType}-${r.targetId}-${r.followUpDate}`} isLoading={followUpsQuery.isLoading} />
      )}

      {tab === 'interactions' && (
        <DataTable caption="CRM interactions" columns={intCols} rows={intQuery.data?.content ?? []} rowKey={(r) => r.id} isLoading={intQuery.isLoading} />
      )}

      {tab === 'customer360' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center gap-3">
            <SelectInput value={activeCustId} onChange={(e) => setCustId(e.target.value)} className="max-w-xs">
              {customers.map((c) => <option key={c.id} value={c.id}>{c.code} — {c.name}</option>)}
            </SelectInput>
            {cust360Query.data && (
              <div className="text-xs text-[var(--text-muted)]">
                Category: <strong>{cust360Query.data.category}</strong> · Credit Limit: <strong>₹{cust360Query.data.creditLimit}</strong> · Outstanding: <strong className="text-[var(--text)]">₹{cust360Query.data.currentOutstanding}</strong>
              </div>
            )}
          </div>
          {cust360Query.data && (
            <div className="grid gap-4 lg:grid-cols-2">
              <div className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4 space-y-2">
                <h2 className="text-sm font-semibold">Recent Interactions ({cust360Query.data.interactions.length})</h2>
                {cust360Query.data.interactions.map((i) => (
                  <div key={i.id} className="rounded border border-[var(--border)] p-2 text-xs">
                    <div className="font-medium">{i.interactionType} · {i.interactionDate}</div>
                    <div className="text-[var(--text-muted)]">{i.summary}</div>
                  </div>
                ))}
              </div>
              <div className="rounded-xl border border-[var(--border)] bg-[var(--surface)] p-4 space-y-2">
                <h2 className="text-sm font-semibold">Recent Sales Orders &amp; Invoices ({cust360Query.data.recentOrders.length} orders / {cust360Query.data.recentInvoices.length} inv)</h2>
                {cust360Query.data.recentInvoices.map((inv) => (
                  <div key={inv.id} className="flex justify-between rounded border border-[var(--border)] p-2 text-xs">
                    <span><strong className="font-mono">{inv.invoiceNo}</strong> ({inv.invoiceDate})</span>
                    <span className="font-mono">₹{inv.totalAmount} · Due ₹{inv.outstandingAmount}</span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      )}

      <ModalDialog open={leadOpen} onClose={() => setLeadOpen(false)} title="Create CRM Lead">
        <form onSubmit={leadForm.handleSubmit((v) => createLeadMut.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Company / Shop Name" required>{(id) => <TextInput id={id} {...leadForm.register('companyName')} />}</FormField>
            <FormField label="Contact Person" required>{(id) => <TextInput id={id} {...leadForm.register('contactPerson')} />}</FormField>
            <FormField label="Phone" required>{(id) => <TextInput id={id} {...leadForm.register('phone')} />}</FormField>
            <FormField label="City">{(id) => <TextInput id={id} {...leadForm.register('city')} />}</FormField>
            <FormField label="Source">{(id) => (
              <SelectInput id={id} {...leadForm.register('source')}>
                <option value="FIELD_VISIT">Field Visit</option>
                <option value="REFERRAL">Referral</option>
                <option value="INDIAMART">IndiaMART</option>
                <option value="WEBSITE">Website</option>
                <option value="COLD_CALL">Cold Call</option>
              </SelectInput>
            )}</FormField>
            <FormField label="Next Follow-Up">{(id) => <TextInput id={id} type="date" {...leadForm.register('nextFollowUpDate')} />}</FormField>
            <FormField label="Est. Monthly Volume (kg)">{(id) => <TextInput id={id} {...leadForm.register('expectedMonthlyKg')} />}</FormField>
            <FormField label="Est. Monthly Value (₹)">{(id) => <TextInput id={id} {...leadForm.register('expectedMonthlyValue')} />}</FormField>
          </div>
          <FormField label="Notes">{(id) => <TextInput id={id} {...leadForm.register('notes')} />}</FormField>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setLeadOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-4 py-1.5 text-sm text-[var(--accent-fg)]">Create Lead</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={intOpen} onClose={() => setIntOpen(false)} title="Log CRM Interaction">
        <form onSubmit={intForm.handleSubmit((v) => intMut.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Lead (optional)">{(id) => (
              <SelectInput id={id} {...intForm.register('leadId')}>
                <option value="">— None —</option>
                {leads.map((l) => <option key={l.id} value={l.id}>{l.leadCode} — {l.companyName}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Customer (optional)">{(id) => (
              <SelectInput id={id} {...intForm.register('customerId')}>
                <option value="">— None —</option>
                {customers.map((c) => <option key={c.id} value={c.id}>{c.code} — {c.name}</option>)}
              </SelectInput>
            )}</FormField>
            <FormField label="Channel" required>{(id) => (
              <SelectInput id={id} {...intForm.register('interactionType')}>
                <option value="CALL">Phone Call</option>
                <option value="VISIT">Field / Factory Visit</option>
                <option value="WHATSAPP">WhatsApp</option>
                <option value="SAMPLE_SENT">Sample Dispatched</option>
                <option value="MEETING">Meeting</option>
              </SelectInput>
            )}</FormField>
            <FormField label="Date" required>{(id) => <TextInput id={id} type="date" {...intForm.register('interactionDate')} />}</FormField>
            <FormField label="Summary" required>{(id) => <TextInput id={id} {...intForm.register('summary')} />}</FormField>
            <FormField label="Next Follow-Up">{(id) => <TextInput id={id} type="date" {...intForm.register('nextFollowUpDate')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setIntOpen(false)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" className="rounded bg-[var(--accent)] px-4 py-1.5 text-sm text-[var(--accent-fg)]">Save Interaction</button></div>
        </form>
      </ModalDialog>

      <ModalDialog open={Boolean(convertLead)} onClose={() => setConvertLead(null)} title={`Convert Lead to Customer — ${convertLead?.companyName ?? ''}`}>
        <form onSubmit={convertForm.handleSubmit((v) => convertMut.mutate(v))} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <FormField label="Customer Code (auto if blank)">{(id) => <TextInput id={id} {...convertForm.register('customerCode')} />}</FormField>
            <FormField label="Category">{(id) => (
              <SelectInput id={id} {...convertForm.register('customerCategory')}>
                <option value="WHOLESALE">WHOLESALE</option>
                <option value="DISTRIBUTOR">DISTRIBUTOR</option>
                <option value="RETAIL">RETAIL</option>
                <option value="MODERN_TRADE">MODERN_TRADE</option>
              </SelectInput>
            )}</FormField>
            <FormField label="Credit Limit (₹)">{(id) => <TextInput id={id} {...convertForm.register('creditLimit')} />}</FormField>
            <FormField label="Payment Terms (Days)">{(id) => <TextInput id={id} type="number" {...convertForm.register('paymentTermsDays')} />}</FormField>
          </div>
          <div className="flex justify-end gap-2"><button type="button" onClick={() => setConvertLead(null)} className="rounded border border-[var(--border)] px-3 py-1.5 text-sm">Cancel</button><button type="submit" className="rounded bg-emerald-600 px-4 py-1.5 text-sm text-white">Convert to Customer</button></div>
        </form>
      </ModalDialog>
    </div>
  );
}
