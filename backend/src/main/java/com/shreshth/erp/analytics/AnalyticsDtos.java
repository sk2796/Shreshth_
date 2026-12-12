package com.shreshth.erp.analytics;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record YieldPoint(
            String batchNumber,
            LocalDate productionDate,
            BigDecimal inputKg,
            BigDecimal flourKg,
            BigDecimal wastageKg,
            BigDecimal yieldPercent,
            boolean yieldAlert
    ) {}

    public record SalesPeriodPoint(
            String periodLabel,
            BigDecimal salesAmount,
            BigDecimal collectionAmount
    ) {}

    public record PartyRank(
            UUID partyId,
            String code,
            String name,
            BigDecimal totalAmount,
            long documentCount
    ) {}

    public record StockSplitRow(
            String itemType,
            BigDecimal qtyKg,
            long packs,
            BigDecimal stockValue
    ) {}

    public record DashboardDto(
            BigDecimal rawStockKg,
            BigDecimal bulkStockKg,
            BigDecimal packedFgKg,
            long packedFgPacks,
            BigDecimal totalStockValue,
            BigDecimal totalSalesRevenue,
            BigDecimal totalCollections,
            BigDecimal receivablesOutstanding,
            BigDecimal payablesOutstanding,
            long reorderAlertsCount,
            long pendingApprovalsCount,
            long yieldAlertsCount,
            List<YieldPoint> yieldTrend,
            List<SalesPeriodPoint> salesTrend,
            List<PartyRank> topCustomers,
            List<PartyRank> topSuppliers,
            List<StockSplitRow> stockSplit
    ) {}

    public record ReportTableDto(
            String reportType,
            String title,
            List<String> columns,
            List<List<String>> rows
    ) {}
}
