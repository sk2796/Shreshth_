export type Role =
  | 'ADMIN'
  | 'PURCHASE'
  | 'STOREKEEPER'
  | 'PRODUCTION'
  | 'PACKAGING'
  | 'SALES'
  | 'DISPATCH'
  | 'ACCOUNTS'
  | 'VIEWER';

export interface UserSummary {
  id: string;
  tenantId: string;
  tenantCode: string;
  tenantName: string;
  username: string;
  email: string;
  fullName: string;
  role: Role;
  active: boolean;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  expiresInSeconds: number;
  user: UserSummary;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  timestamp?: string;
  correlationId?: string;
  errors?: Record<string, string>;
}

export interface TenantDto {
  id: string;
  code: string;
  name: string;
  gstin?: string | null;
  stateCode?: string | null;
  address?: string | null;
  phone?: string | null;
  email?: string | null;
  expectedYieldMin: string;
  expectedYieldMax: string;
  active: boolean;
}

export interface UserDto {
  id: string;
  username: string;
  email: string;
  fullName: string;
  role: Role;
  active: boolean;
  failedLoginAttempts: number;
  lockedUntil?: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AuditEventDto {
  id: string;
  actor: string;
  action: string;
  entityType: string;
  entityId: string;
  occurredAt: string;
  oldValue?: string | null;
  newValue?: string | null;
  correlationId?: string | null;
  summary?: string | null;
}

export interface UnitDto {
  id: string;
  code: string;
  name: string;
  conversionToKg: string;
  active: boolean;
}

export interface TaxRateDto {
  id: string;
  code: string;
  name: string;
  hsnCode: string;
  cgstPercent: string;
  sgstPercent: string;
  igstPercent: string;
  active: boolean;
}

export type WarehouseType =
  | 'RAW_GRAIN'
  | 'PACKAGING_STORE'
  | 'BULK_FLOUR'
  | 'FINISHED_GOODS'
  | 'BYPRODUCT'
  | 'VIRTUAL_JOB_WORKER';

export interface WarehouseDto {
  id: string;
  code: string;
  name: string;
  warehouseType: WarehouseType;
  address?: string | null;
  capacityKg?: string | null;
  active: boolean;
}

export type VendorType = 'FARMER' | 'GRAIN_TRADER' | 'PACKAGING_VENDOR' | 'JOB_WORKER';

export interface FarmerDto {
  id: string;
  code: string;
  name: string;
  vendorType?: VendorType;
  gstin?: string | null;
  stateCode?: string | null;
  phone: string;
  village?: string | null;
  district?: string | null;
  state?: string | null;
  address?: string | null;
  bankAccountNo?: string | null;
  ifscCode?: string | null;
  upiId?: string | null;
  paymentTermsDays?: number;
  creditLimit?: string;
  materialsSupplied?: string | null;
  openingBalance: string;
  active: boolean;
}

export type CustomerCategory = 'WHOLESALE' | 'RETAIL' | 'DISTRIBUTOR';

export interface CustomerDto {
  id: string;
  code: string;
  name: string;
  tradeName?: string | null;
  customerCategory?: CustomerCategory;
  territory?: string | null;
  gstin?: string | null;
  stateCode?: string | null;
  phone?: string | null;
  email?: string | null;
  billingAddress?: string | null;
  shippingAddress?: string | null;
  creditLimit: string;
  paymentTermsDays: number;
  openingBalance: string;
  active: boolean;
}

export type ProductCategory =
  | 'RAW_WHEAT'
  | 'RAW_DAL'
  | 'RAW_SPICE'
  | 'PACKAGING_MATERIAL'
  | 'BULK_FLOUR'
  | 'RETAIL_PACK'
  | 'BYPRODUCT_BRAN';

export type ItemType = 'RAW_MATERIAL' | 'PACKAGING_MATERIAL' | 'SEMI_FINISHED' | 'FINISHED_GOOD' | 'BYPRODUCT';

export interface ProductDto {
  id: string;
  code: string;
  name: string;
  category: ProductCategory;
  itemType: ItemType;
  hsnCode: string;
  taxRateId: string;
  taxRateCode: string;
  baseUnitId: string;
  baseUnitCode: string;
  shelfLifeDays?: number | null;
  fssaiLicenseNo?: string | null;
  description?: string | null;
  active: boolean;
}

export interface SkuDto {
  id: string;
  productId: string;
  productCode: string;
  productName: string;
  itemType: ItemType;
  unitId: string;
  unitCode: string;
  code: string;
  name: string;
  packWeightKg: string;
  mrp: string;
  defaultSellingPrice: string;
  reorderLevelQty: string;
  barcode?: string | null;
  active: boolean;
  sellable: boolean;
}

export interface PriceListItemDto {
  id: string;
  skuId: string;
  skuCode: string;
  skuName: string;
  unitPrice: string;
  minOrderQty: string;
}

export interface PriceListDto {
  id: string;
  code: string;
  name: string;
  effectiveFrom: string;
  effectiveTo?: string | null;
  isDefault: boolean;
  active: boolean;
  items: PriceListItemDto[];
}

export interface BomDto {
  id: string;
  code: string;
  name: string;
  bomType: 'PRODUCTION' | 'PACKAGING';
  outputSkuId: string;
  outputSkuCode: string;
  outputSkuName: string;
  outputQty: string;
  expectedYieldPercent: string;
  versionNo: number;
  active: boolean;
  components: {
    id: string;
    componentSkuId: string;
    componentSkuCode: string;
    componentSkuName: string;
    qtyPerBatch: string;
    isPackaging: boolean;
    notes?: string | null;
  }[];
}

export interface StockSummaryRow {
  skuId: string;
  skuCode: string;
  skuName: string;
  itemType: ItemType;
  warehouseId: string;
  warehouseCode: string;
  warehouseName: string;
  warehouseType: WarehouseType;
  onHandQty: string;
  onHandPacks: number;
  stockValue: string;
  reorderLevelQty: string;
  belowReorder: boolean;
}

export interface StockBatchDto {
  id: string;
  batchNumber: string;
  skuId: string;
  skuCode: string;
  skuName: string;
  warehouseId: string;
  warehouseCode: string;
  warehouseName: string;
  itemType: ItemType;
  receivedDate: string;
  mfgDate?: string | null;
  expiryDate?: string | null;
  initialQty: string;
  remainingQty: string;
  packCount: number;
  remainingPackCount: number;
  unitCost: string;
  moisturePercent?: string | null;
  qualityStatus: 'PENDING' | 'RELEASED' | 'HOLD' | 'REJECTED';
  status: 'AVAILABLE' | 'EXHAUSTED' | 'BLOCKED';
}

export interface StockTransactionDto {
  id: string;
  txNo: string;
  txDate: string;
  txType: string;
  skuCode: string;
  skuName: string;
  batchNumber: string;
  warehouseCode: string;
  inwardQty: string;
  outwardQty: string;
  balanceAfter: string;
  unitCost: string;
  totalValue: string;
  remarks?: string | null;
}

export interface StockAdjustmentDto {
  id: string;
  adjustmentNo: string;
  adjustmentDate: string;
  batchNumber: string;
  skuCode: string;
  warehouseCode: string;
  quantityDelta: string;
  reason: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  approvedBy?: string | null;
}

export interface PoDto {
  id: string;
  poNo: string;
  poDate: string;
  vendorId: string;
  vendorCode: string;
  vendorName: string;
  warehouseId: string;
  warehouseCode: string;
  status: string;
  totalAmount: string;
  lines: {
    id: string;
    skuId: string;
    skuCode: string;
    skuName: string;
    orderedQty: string;
    receivedQty: string;
    unitRate: string;
    taxRateId: string;
    lineAmount: string;
  }[];
}

export interface GrnDto {
  id: string;
  grnNo: string;
  receiptDate: string;
  vendorId: string;
  vendorCode: string;
  vendorName: string;
  poId?: string | null;
  poNo?: string | null;
  warehouseId: string;
  warehouseCode: string;
  vehicleNo?: string | null;
  weighbridgeSlipNo?: string | null;
  status: string;
  qcStatus: string;
  lines: {
    id: string;
    poLineId?: string | null;
    skuId: string;
    skuCode: string;
    skuName: string;
    receivedQty: string;
    acceptedQty: string;
    rejectedQty: string;
    invoicedQty: string;
    unitRate: string;
    moisturePercent?: string | null;
    batchNumber: string;
  }[];
}

export interface PurchaseInvoiceDto {
  id: string;
  invoiceNo: string;
  vendorInvoiceNo: string;
  invoiceDate: string;
  dueDate: string;
  vendorId: string;
  vendorCode: string;
  vendorName: string;
  taxableAmount: string;
  cgstAmount: string;
  sgstAmount: string;
  igstAmount: string;
  totalAmount: string;
  paidAmount: string;
  outstandingAmount: string;
  status: string;
  hasRateDiscrepancy: boolean;
}

export interface VendorPaymentDto {
  id: string;
  paymentNo: string;
  paymentDate: string;
  vendorId: string;
  vendorName: string;
  paymentMode: string;
  referenceNo?: string | null;
  amount: string;
  unallocatedAmount: string;
}

export interface VendorLedgerResponse {
  vendorId: string;
  vendorCode: string;
  vendorName: string;
  openingBalance: string;
  totalBilled: string;
  totalReturns: string;
  totalPaid: string;
  currentPayable: string;
  entries: {
    date: string;
    documentNo: string;
    type: string;
    creditAmount: string;
    debitAmount: string;
    runningBalance: string;
    remarks: string;
  }[];
}

export interface LedgerAccountDto {
  id: string;
  code: string;
  name: string;
  accountType: 'ASSET' | 'LIABILITY' | 'EQUITY' | 'REVENUE' | 'EXPENSE';
  accountGroup: string;
  systemRole?: string | null;
  system: boolean;
}

export interface JournalEntryDto {
  id: string;
  entryNo: string;
  entryDate: string;
  sourceType: string;
  description: string;
  status: string;
  totalDebit: string;
  totalCredit: string;
  lines: {
    id: string;
    accountCode: string;
    accountName: string;
    debit: string;
    credit: string;
    narration?: string | null;
  }[];
}

export interface TrialBalanceRow {
  accountId: string;
  accountCode: string;
  accountName: string;
  accountType: string;
  accountGroup: string;
  totalDebit: string;
  totalCredit: string;
  netBalance: string;
}

export interface ApprovalLogDto {
  id: string;
  approvalType: string;
  referenceType: string;
  referenceId: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  requestedBy: string;
  requestedAt: string;
  approvedBy?: string | null;
  reason?: string | null;
}

export interface ProductionOrderDto {
  id: string;
  batchNumber: string;
  productionDate: string;
  inputSkuId: string;
  inputSkuCode: string;
  inputSkuName: string;
  outputSkuId: string;
  outputSkuCode: string;
  outputSkuName: string;
  byproductSkuCode?: string | null;
  sourceWarehouseCode: string;
  outputWarehouseCode: string;
  machineLine?: string | null;
  supervisorName?: string | null;
  plannedInputKg: string;
  actualInputKg: string;
  flourOutputKg: string;
  byproductKg: string;
  wastageKg: string;
  yieldPercent: string;
  yieldAlert: boolean;
  effectiveFlourKg: string;
  effectiveByproductKg: string;
  effectiveWastageKg: string;
  effectiveYieldPercent: string;
  rawMaterialCost: string;
  directLabourCost: string;
  overheadCost: string;
  totalWipCost: string;
  outputUnitCost: string;
  qualityStatus: string;
  status: 'PLANNED' | 'ISSUED' | 'CLOSED';
  closedAt?: string | null;
  closedBy?: string | null;
}

export interface JobWorkOrderDto {
  id: string;
  orderNo: string;
  orderDate: string;
  jobWorkerId: string;
  jobWorkerCode: string;
  jobWorkerName: string;
  virtualWarehouseId: string;
  virtualWarehouseCode: string;
  inputSkuId: string;
  inputSkuCode: string;
  outputSkuId: string;
  outputSkuCode: string;
  plannedSendKg: string;
  sentKg: string;
  receivedOutputKg: string;
  returnedScrapKg: string;
  rejectedKg: string;
  processLossKg: string;
  balanceAtJobWorkerKg: string;
  jobWorkRatePerKg: string;
  totalCharges: string;
  status: 'OPEN' | 'ISSUED' | 'PARTIALLY_RECEIVED' | 'RECONCILED';
}

export interface PackingMaterialIssueDto {
  id: string;
  packagingSkuId: string;
  packagingSkuCode: string;
  packagingSkuName: string;
  warehouseId: string;
  warehouseCode: string;
  issuedQty: string;
  usedQty: string;
  returnedQty: string;
  damagedQty: string;
  unitCost: string;
  totalCost: string;
}

export interface PackingOrderDto {
  id: string;
  packingNo: string;
  packingDate: string;
  productionOrderId?: string | null;
  productionBatchNumber?: string | null;
  sourceBatchId?: string | null;
  sourceBatchNumber?: string | null;
  bulkSkuId: string;
  bulkSkuCode: string;
  bulkWarehouseCode: string;
  targetSkuId: string;
  targetSkuCode: string;
  targetSkuName: string;
  targetWarehouseCode: string;
  lineName?: string | null;
  packWeightKg: string;
  plannedBulkKg: string;
  bulkIssuedKg: string;
  expectedPackCount: number;
  actualPackCount: number;
  packedEquivalentKg: string;
  remainingBulkKg: string;
  packingLossKg: string;
  lossPercent: string;
  lossAlert: boolean;
  bulkCost: string;
  packagingMaterialCost: string;
  labourOverheadCost: string;
  totalPackedCost: string;
  costPerPack: string;
  mfgDate?: string | null;
  expiryDate?: string | null;
  mrp: string;
  qualityStatus: string;
  status: 'OPEN' | 'ISSUED' | 'RECONCILED';
  outputBatchId?: string | null;
  outputBatchNumber?: string | null;
  varianceReason?: string | null;
  remarks?: string | null;
  materialIssues: PackingMaterialIssueDto[];
}

export interface PackagingJobWorkOrderDto {
  id: string;
  orderNo: string;
  orderDate: string;
  expectedReturnDate?: string | null;
  contractorId: string;
  contractorCode: string;
  contractorName: string;
  virtualWarehouseId: string;
  virtualWarehouseCode: string;
  bulkSkuId: string;
  bulkSkuCode: string;
  targetSkuId: string;
  targetSkuCode: string;
  targetSkuName: string;
  packWeightKg: string;
  plannedBulkKg: string;
  bulkSentKg: string;
  packagingSentUnits: string;
  receivedPackCount: number;
  receivedEquivalentKg: string;
  returnedBulkKg: string;
  returnedPkgUnits: string;
  damagedPkgUnits: string;
  processLossKg: string;
  bulkBalanceAtContractorKg: string;
  packagingBalanceAtContractorUnits: string;
  ratePerPack: string;
  totalCharges: string;
  status: 'OPEN' | 'ISSUED' | 'PARTIALLY_RECEIVED' | 'RECONCILED';
  remarks?: string | null;
}

export interface FinishedGoodsStockRow {
  skuId: string;
  skuCode: string;
  skuName: string;
  itemType: 'SEMI_FINISHED' | 'FINISHED_GOOD';
  warehouseId: string;
  warehouseCode: string;
  warehouseName: string;
  packWeightKg: string;
  mrp: string;
  releasedQtyKg: string;
  releasedPacks: number;
  holdQtyKg: string;
  holdPacks: number;
  stockValue: string;
  reorderLevelQty: string;
  belowReorder: boolean;
  nearestExpiryDate?: string | null;
  daysToNearestExpiry?: number | null;
}

export interface TraceLinkDto {
  stage: string;
  documentNo: string;
  eventDate: string;
  detail: string;
  skuCode: string;
  batchNumber: string;
  quantity: string;
  batchId?: string | null;
}

export interface BatchTraceabilityDto {
  batch: StockBatchDto;
  lineage: TraceLinkDto[];
}

export interface QuotationDto {
  id: string;
  quoteNo: string;
  quoteDate: string;
  validUntil?: string | null;
  customerId: string;
  customerCode: string;
  customerName: string;
  subtotal: string;
  discountAmount: string;
  taxAmount: string;
  totalAmount: string;
  status: string;
}

export interface SalesOrderLineDto {
  id: string;
  skuId: string;
  skuCode: string;
  skuName: string;
  orderedPacks: number;
  dispatchedPacks: number;
  invoicedPacks: number;
  unitRate: string;
  discountPct: string;
  taxRateId: string;
  taxRateCode: string;
  taxableAmount: string;
  taxAmount: string;
  lineTotal: string;
}

export interface SalesOrderDto {
  id: string;
  orderNo: string;
  orderDate: string;
  expectedDispatchDate?: string | null;
  customerId: string;
  customerCode: string;
  customerName: string;
  warehouseId: string;
  warehouseCode: string;
  subtotal: string;
  discountAmount: string;
  taxAmount: string;
  totalAmount: string;
  creditOverridePending: boolean;
  creditOverrideApproved: boolean;
  discountOverridePending: boolean;
  status: string;
  lines: SalesOrderLineDto[];
}

export interface DeliveryChallanDto {
  id: string;
  challanNo: string;
  dispatchDate: string;
  customerId: string;
  customerCode: string;
  customerName: string;
  salesOrderId?: string | null;
  salesOrderNo?: string | null;
  warehouseCode: string;
  vehicleNo?: string | null;
  transporterName?: string | null;
  lrNo?: string | null;
  totalCogs: string;
  status: string;
}

export interface SalesInvoiceDto {
  id: string;
  invoiceNo: string;
  invoiceDate: string;
  dueDate: string;
  customerId: string;
  customerCode: string;
  customerName: string;
  customerGstin?: string | null;
  challanNo?: string | null;
  interState: boolean;
  taxableAmount: string;
  cgstAmount: string;
  sgstAmount: string;
  igstAmount: string;
  totalAmount: string;
  paidAmount: string;
  creditedAmount: string;
  outstandingAmount: string;
  status: string;
}

export interface CreditNoteDto {
  id: string;
  creditNoteNo: string;
  noteDate: string;
  customerCode: string;
  customerName: string;
  invoiceNo?: string | null;
  reason: string;
  taxableAmount: string;
  totalAmount: string;
}

export interface CustomerReceiptDto {
  id: string;
  receiptNo: string;
  receiptDate: string;
  customerId: string;
  customerCode: string;
  customerName: string;
  paymentMode: string;
  referenceNo?: string | null;
  amount: string;
  unallocatedAmount: string;
}

export interface CustomerLedgerDto {
  customerId: string;
  customerCode: string;
  customerName: string;
  creditLimit: string;
  openingBalance: string;
  totalInvoiced: string;
  totalCredited: string;
  totalReceived: string;
  currentOutstanding: string;
  entries: {
    date: string;
    docType: string;
    docNo: string;
    description: string;
    debit: string;
    credit: string;
    balance: string;
  }[];
}

export interface AgeingBucketRow {
  customerId: string;
  customerCode: string;
  customerName: string;
  currentNotDue: string;
  days1To30: string;
  days31To60: string;
  days61To90: string;
  daysOver90: string;
  totalOutstanding: string;
}

export interface DashboardDto {
  rawStockKg: string;
  bulkStockKg: string;
  packedFgKg: string;
  packedFgPacks: number;
  totalStockValue: string;
  totalSalesRevenue: string;
  totalCollections: string;
  receivablesOutstanding: string;
  payablesOutstanding: string;
  reorderAlertsCount: number;
  pendingApprovalsCount: number;
  yieldAlertsCount: number;
  yieldTrend: {
    batchNumber: string;
    productionDate: string;
    inputKg: string;
    flourKg: string;
    wastageKg: string;
    yieldPercent: string;
    yieldAlert: boolean;
  }[];
  salesTrend: {
    periodLabel: string;
    salesAmount: string;
    collectionAmount: string;
  }[];
  topCustomers: {
    partyId: string;
    code: string;
    name: string;
    totalAmount: string;
    documentCount: number;
  }[];
  topSuppliers: {
    partyId: string;
    code: string;
    name: string;
    totalAmount: string;
    documentCount: number;
  }[];
  stockSplit: {
    itemType: string;
    qtyKg: string;
    packs: number;
    stockValue: string;
  }[];
}

export interface ReportTableDto {
  reportType: string;
  title: string;
  columns: string[];
  rows: string[][];
}

export interface ImportResultDto {
  entity: string;
  totalRows: number;
  importedCount: number;
  failedCount: number;
  errors: { rowNumber: number; identifier: string; error: string }[];
}

export type LeadStage = 'NEW' | 'CONTACTED' | 'QUALIFIED' | 'PROPOSAL_SENT' | 'WON' | 'LOST';

export interface CrmLeadDto {
  id: string;
  leadCode: string;
  companyName: string;
  contactPerson: string;
  phone: string;
  email?: string | null;
  city?: string | null;
  territory?: string | null;
  source: string;
  stage: LeadStage;
  expectedMonthlyKg: string;
  expectedMonthlyValue: string;
  ownerUsername?: string | null;
  nextFollowUpDate?: string | null;
  convertedCustomerId?: string | null;
  convertedCustomerCode?: string | null;
  notes?: string | null;
}

export interface CrmInteractionDto {
  id: string;
  leadId?: string | null;
  leadCode?: string | null;
  customerId?: string | null;
  customerName?: string | null;
  interactionType: string;
  interactionDate: string;
  summary: string;
  outcome?: string | null;
  nextFollowUpDate?: string | null;
  loggedBy: string;
}

export interface CrmFollowUpDto {
  targetType: 'LEAD' | 'CUSTOMER';
  targetId: string;
  targetName: string;
  phone: string;
  stageOrCategory: string;
  followUpDate: string;
  overdue: boolean;
  contextNote: string;
}

export interface Customer360Dto {
  customerId: string;
  customerCode: string;
  customerName: string;
  category: CustomerCategory;
  creditLimit: string;
  currentOutstanding: string;
  interactions: CrmInteractionDto[];
  recentOrders: SalesOrderDto[];
  recentInvoices: SalesInvoiceDto[];
}
