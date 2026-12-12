package com.shreshth.erp.analytics;

import com.shreshth.erp.approvals.ApprovalLogRepository;
import com.shreshth.erp.approvals.ApprovalStatus;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.inventory.InventoryDtos;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.masters.entity.ItemType;
import com.shreshth.erp.procurement.entity.PurchaseInvoice;
import com.shreshth.erp.procurement.repository.PurchaseInvoiceRepository;
import com.shreshth.erp.production.ProductionOrder;
import com.shreshth.erp.production.ProductionOrderRepository;
import com.shreshth.erp.sales.entity.CustomerReceipt;
import com.shreshth.erp.sales.entity.SalesInvoice;
import com.shreshth.erp.sales.repository.CustomerReceiptRepository;
import com.shreshth.erp.sales.repository.SalesInvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class DashboardService {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final InventoryService inventoryService;
    private final ProductionOrderRepository productionOrderRepository;
    private final SalesInvoiceRepository salesInvoiceRepository;
    private final CustomerReceiptRepository receiptRepository;
    private final PurchaseInvoiceRepository purchaseInvoiceRepository;
    private final ApprovalLogRepository approvalLogRepository;

    public DashboardService(
            InventoryService inventoryService,
            ProductionOrderRepository productionOrderRepository,
            SalesInvoiceRepository salesInvoiceRepository,
            CustomerReceiptRepository receiptRepository,
            PurchaseInvoiceRepository purchaseInvoiceRepository,
            ApprovalLogRepository approvalLogRepository
    ) {
        this.inventoryService = inventoryService;
        this.productionOrderRepository = productionOrderRepository;
        this.salesInvoiceRepository = salesInvoiceRepository;
        this.receiptRepository = receiptRepository;
        this.purchaseInvoiceRepository = purchaseInvoiceRepository;
        this.approvalLogRepository = approvalLogRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsDtos.DashboardDto getDashboard() {
        List<InventoryDtos.StockSummaryRow> summary = inventoryService.getStockSummary();
        BigDecimal rawKg = ScaleConstants.weight(BigDecimal.ZERO);
        BigDecimal bulkKg = ScaleConstants.weight(BigDecimal.ZERO);
        BigDecimal fgKg = ScaleConstants.weight(BigDecimal.ZERO);
        long fgPacks = 0L;
        BigDecimal totalVal = ScaleConstants.money(BigDecimal.ZERO);
        long reorderAlerts = 0L;

        Map<ItemType, BigDecimal[]> splitMap = new EnumMap<>(ItemType.class);
        Map<ItemType, Long> splitPacks = new EnumMap<>(ItemType.class);
        for (InventoryDtos.StockSummaryRow row : summary) {
            totalVal = totalVal.add(row.stockValue());
            if (row.belowReorder()) reorderAlerts++;
            if (row.itemType() == ItemType.RAW_MATERIAL) rawKg = rawKg.add(row.onHandQty());
            if (row.itemType() == ItemType.SEMI_FINISHED) bulkKg = bulkKg.add(row.onHandQty());
            if (row.itemType() == ItemType.FINISHED_GOOD) {
                fgKg = fgKg.add(row.onHandQty());
                fgPacks += row.onHandPacks();
            }
            splitMap.merge(row.itemType(), new BigDecimal[]{row.onHandQty(), row.stockValue()},
                    (a, b) -> new BigDecimal[]{a[0].add(b[0]), a[1].add(b[1])});
            splitPacks.merge(row.itemType(), row.onHandPacks(), Long::sum);
        }

        List<AnalyticsDtos.StockSplitRow> stockSplit = splitMap.entrySet().stream()
                .map(e -> new AnalyticsDtos.StockSplitRow(
                        e.getKey().name(),
                        ScaleConstants.weight(e.getValue()[0]),
                        splitPacks.getOrDefault(e.getKey(), 0L),
                        ScaleConstants.money(e.getValue()[1])))
                .toList();

        List<ProductionOrder> prodOrders = productionOrderRepository.findAll().stream()
                .filter(p -> "CLOSED".equals(p.getStatus()))
                .sorted(Comparator.comparing(ProductionOrder::getProductionDate))
                .toList();
        List<AnalyticsDtos.YieldPoint> yieldTrend = prodOrders.stream()
                .map(p -> new AnalyticsDtos.YieldPoint(
                        p.getBatchNumber(), p.getProductionDate(),
                        p.getActualInputKg(), p.getFlourOutputKg(), p.getWastageKg(),
                        p.getYieldPercent(), p.isYieldAlert()))
                .toList();
        long yieldAlerts = prodOrders.stream().filter(ProductionOrder::isYieldAlert).count();

        List<SalesInvoice> salesInvoices = salesInvoiceRepository.findAll();
        List<CustomerReceipt> receipts = receiptRepository.findAll();
        BigDecimal totalSales = salesInvoices.stream().map(SalesInvoice::getTotalAmount)
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);
        BigDecimal totalCollections = receipts.stream().map(CustomerReceipt::getAmount)
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);
        BigDecimal arOutstanding = salesInvoices.stream()
                .map(i -> i.getTotalAmount().subtract(i.getPaidAmount()).subtract(i.getCreditedAmount()).max(BigDecimal.ZERO))
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);

        List<PurchaseInvoice> purchaseInvoices = purchaseInvoiceRepository.findAll();
        BigDecimal apOutstanding = purchaseInvoices.stream()
                .map(i -> i.getTotalAmount().subtract(i.getPaidAmount()).max(BigDecimal.ZERO))
                .reduce(ScaleConstants.money(BigDecimal.ZERO), BigDecimal::add);

        Map<String, BigDecimal[]> monthlyTrend = new TreeMap<>();
        for (SalesInvoice i : salesInvoices) {
            String m = i.getInvoiceDate().format(MONTH_FMT);
            monthlyTrend.merge(m, new BigDecimal[]{i.getTotalAmount(), BigDecimal.ZERO},
                    (a, b) -> new BigDecimal[]{a[0].add(b[0]), a[1]});
        }
        for (CustomerReceipt r : receipts) {
            String m = r.getReceiptDate().format(MONTH_FMT);
            monthlyTrend.merge(m, new BigDecimal[]{BigDecimal.ZERO, r.getAmount()},
                    (a, b) -> new BigDecimal[]{a[0], a[1].add(b[1])});
        }
        List<AnalyticsDtos.SalesPeriodPoint> salesTrend = monthlyTrend.entrySet().stream()
                .map(e -> new AnalyticsDtos.SalesPeriodPoint(
                        e.getKey(),
                        ScaleConstants.money(e.getValue()[0]),
                        ScaleConstants.money(e.getValue()[1])))
                .toList();

        List<AnalyticsDtos.PartyRank> topCustomers = rankParties(
                salesInvoices,
                i -> i.getCustomer().getId(),
                i -> i.getCustomer().getCode(),
                i -> i.getCustomer().getName(),
                SalesInvoice::getTotalAmount);

        List<AnalyticsDtos.PartyRank> topSuppliers = rankParties(
                purchaseInvoices,
                i -> i.getVendor().getId(),
                i -> i.getVendor().getCode(),
                i -> i.getVendor().getName(),
                PurchaseInvoice::getTotalAmount);

        long pendingApprovals = approvalLogRepository.findAll().stream()
                .filter(a -> a.getStatus() == ApprovalStatus.PENDING)
                .count();

        return new AnalyticsDtos.DashboardDto(
                ScaleConstants.weight(rawKg),
                ScaleConstants.weight(bulkKg),
                ScaleConstants.weight(fgKg),
                fgPacks,
                ScaleConstants.money(totalVal),
                ScaleConstants.money(totalSales),
                ScaleConstants.money(totalCollections),
                ScaleConstants.money(arOutstanding),
                ScaleConstants.money(apOutstanding),
                reorderAlerts,
                pendingApprovals,
                yieldAlerts,
                yieldTrend,
                salesTrend,
                topCustomers,
                topSuppliers,
                stockSplit
        );
    }

    @Transactional(readOnly = true)
    public AnalyticsDtos.ReportTableDto getReport(String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "yield-wastage" -> {
                var rows = productionOrderRepository.findAll().stream()
                        .sorted(Comparator.comparing(ProductionOrder::getProductionDate).reversed())
                        .map(p -> List.of(
                                p.getBatchNumber(), p.getProductionDate().toString(),
                                p.getInputSku().getCode(), p.getOutputSku().getCode(),
                                p.getActualInputKg().toPlainString(), p.getFlourOutputKg().toPlainString(),
                                p.getByproductKg().toPlainString(), p.getWastageKg().toPlainString(),
                                p.getYieldPercent().toPlainString() + "%",
                                p.isYieldAlert() ? "ALERT" : "OK"))
                        .toList();
                yield new AnalyticsDtos.ReportTableDto(type, "Milling Yield & Wastage Register",
                        List.of("Batch No", "Date", "Input SKU", "Output SKU", "Input (kg)", "Flour (kg)", "Bran (kg)", "Wastage (kg)", "Yield %", "Alert"),
                        rows);
            }
            case "stock-valuation" -> {
                var rows = inventoryService.getStockSummary().stream()
                        .map(s -> List.of(
                                s.skuCode(), s.skuName(), s.itemType().name(),
                                s.warehouseCode(), s.onHandQty().toPlainString(),
                                String.valueOf(s.onHandPacks()), s.stockValue().toPlainString(),
                                s.belowReorder() ? "LOW STOCK" : "OK"))
                        .toList();
                yield new AnalyticsDtos.ReportTableDto(type, "Inventory Valuation & Reorder Report",
                        List.of("SKU", "Name", "Class", "Warehouse", "On Hand (kg)", "Packs", "Value (INR)", "Status"),
                        rows);
            }
            case "gst-sales" -> {
                var rows = salesInvoiceRepository.findAll().stream()
                        .sorted(Comparator.comparing(SalesInvoice::getInvoiceDate).reversed())
                        .map(i -> List.of(
                                i.getInvoiceNo(), i.getInvoiceDate().toString(),
                                i.getCustomer().getName(), i.getCustomer().getGstin() != null ? i.getCustomer().getGstin() : "-",
                                i.getTaxableAmount().toPlainString(), i.getCgstAmount().toPlainString(),
                                i.getSgstAmount().toPlainString(), i.getIgstAmount().toPlainString(),
                                i.getTotalAmount().toPlainString()))
                        .toList();
                yield new AnalyticsDtos.ReportTableDto(type, "GST Output Tax Register (Sales)",
                        List.of("Invoice No", "Date", "Customer", "GSTIN", "Taxable", "CGST", "SGST", "IGST", "Total (INR)"),
                        rows);
            }
            default -> throw new DomainException.ResourceNotFoundException("Unknown report type: " + type);
        };
    }

    private <T> List<AnalyticsDtos.PartyRank> rankParties(
            List<T> docs,
            java.util.function.Function<T, UUID> idFn,
            java.util.function.Function<T, String> codeFn,
            java.util.function.Function<T, String> nameFn,
            java.util.function.Function<T, BigDecimal> amtFn
    ) {
        record Acc(UUID id, String code, String name, BigDecimal total, long count) {}
        Map<UUID, Acc> map = new LinkedHashMap<>();
        for (T doc : docs) {
            UUID id = idFn.apply(doc);
            BigDecimal amt = amtFn.apply(doc);
            map.compute(id, (_, cur) -> cur == null
                    ? new Acc(id, codeFn.apply(doc), nameFn.apply(doc), amt, 1L)
                    : new Acc(id, cur.code(), cur.name(), cur.total().add(amt), cur.count() + 1L));
        }
        return map.values().stream()
                .sorted(Comparator.comparing(Acc::total).reversed())
                .limit(5)
                .map(a -> new AnalyticsDtos.PartyRank(a.id(), a.code(), a.name(), ScaleConstants.money(a.total()), a.count()))
                .toList();
    }
}
