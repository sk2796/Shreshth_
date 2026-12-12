package com.shreshth.erp.importexport;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.shreshth.erp.analytics.DashboardService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.masters.repository.CustomerRepository;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.masters.repository.SkuRepository;
import com.shreshth.erp.production.ProductionOrderRepository;
import com.shreshth.erp.sales.repository.SalesInvoiceRepository;
import com.shreshth.erp.sales.service.ReceivablesService;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Unified Excel (.xlsx), CSV, and PDF exporter for all ERP lists and MIS reports.
 */
@Service
public class TabularExportService {

    public record ExportPayload(String filename, String contentType, byte[] bytes) {}

    private final FarmerRepository farmerRepository;
    private final CustomerRepository customerRepository;
    private final SkuRepository skuRepository;
    private final InventoryService inventoryService;
    private final ProductionOrderRepository productionRepository;
    private final SalesInvoiceRepository salesInvoiceRepository;
    private final ReceivablesService receivablesService;
    private final DashboardService dashboardService;

    public TabularExportService(
            FarmerRepository farmerRepository,
            CustomerRepository customerRepository,
            SkuRepository skuRepository,
            InventoryService inventoryService,
            ProductionOrderRepository productionRepository,
            SalesInvoiceRepository salesInvoiceRepository,
            ReceivablesService receivablesService,
            DashboardService dashboardService
    ) {
        this.farmerRepository = farmerRepository;
        this.customerRepository = customerRepository;
        this.skuRepository = skuRepository;
        this.inventoryService = inventoryService;
        this.productionRepository = productionRepository;
        this.salesInvoiceRepository = salesInvoiceRepository;
        this.receivablesService = receivablesService;
        this.dashboardService = dashboardService;
    }

    @Transactional(readOnly = true)
    public ExportPayload exportResource(String resource, String format) {
        String res = resource.toLowerCase(Locale.ROOT);
        String fmt = format.toLowerCase(Locale.ROOT);

        String title;
        List<String> headers;
        List<List<String>> rows;

        switch (res) {
            case "farmers" -> {
                title = "Farmers & Vendors";
                headers = List.of("Code", "Name", "Type", "Phone", "GSTIN", "State", "Opening Balance");
                rows = farmerRepository.findAll().stream()
                        .map(f -> List.of(f.getCode(), f.getName(), f.getVendorType().name(),
                                safe(f.getPhone()), safe(f.getGstin()), safe(f.getState()), f.getOpeningBalance().toPlainString()))
                        .toList();
            }
            case "customers" -> {
                title = "Customers";
                headers = List.of("Code", "Name", "Category", "Phone", "GSTIN", "State Code", "Credit Limit", "Terms Days");
                rows = customerRepository.findAll().stream()
                        .map(c -> List.of(c.getCode(), c.getName(), c.getCustomerCategory().name(),
                                safe(c.getPhone()), safe(c.getGstin()), safe(c.getStateCode()),
                                c.getCreditLimit().toPlainString(), String.valueOf(c.getPaymentTermsDays())))
                        .toList();
            }
            case "skus" -> {
                title = "Products & SKUs";
                headers = List.of("SKU Code", "SKU Name", "Product", "Class", "Pack Wt (kg)", "MRP", "Selling Price", "Reorder Level");
                rows = skuRepository.findAll().stream()
                        .map(s -> List.of(s.getCode(), s.getName(), s.getProduct().getName(),
                                s.getProduct().getItemType().name(), s.getPackWeightKg().toPlainString(),
                                s.getMrp().toPlainString(), s.getDefaultSellingPrice().toPlainString(),
                                s.getReorderLevelQty().toPlainString()))
                        .toList();
            }
            case "stock-summary" -> {
                title = "Inventory Stock Summary";
                headers = List.of("SKU", "Name", "Class", "Warehouse", "On Hand (kg)", "Packs", "Value (INR)", "Low Stock");
                rows = inventoryService.getStockSummary().stream()
                        .map(s -> List.of(s.skuCode(), s.skuName(), s.itemType().name(), s.warehouseCode(),
                                s.onHandQty().toPlainString(), String.valueOf(s.onHandPacks()),
                                s.stockValue().toPlainString(), s.belowReorder() ? "YES" : "NO"))
                        .toList();
            }
            case "production" -> {
                title = "Production & Milling Batches";
                headers = List.of("Batch No", "Date", "Input SKU", "Output SKU", "Input kg", "Flour kg", "Bran kg", "Wastage kg", "Yield %", "Status");
                rows = productionRepository.findAll().stream()
                        .map(p -> List.of(p.getBatchNumber(), p.getProductionDate().toString(),
                                p.getInputSku().getCode(), p.getOutputSku().getCode(),
                                p.getActualInputKg().toPlainString(), p.getFlourOutputKg().toPlainString(),
                                p.getByproductKg().toPlainString(), p.getWastageKg().toPlainString(),
                                p.getYieldPercent().toPlainString(), p.getStatus()))
                        .toList();
            }
            case "sales-invoices" -> {
                title = "GST Sales Invoices";
                headers = List.of("Invoice No", "Date", "Due Date", "Customer", "Taxable", "CGST", "SGST", "IGST", "Total", "Paid");
                rows = salesInvoiceRepository.findAll().stream()
                        .map(i -> List.of(i.getInvoiceNo(), i.getInvoiceDate().toString(), i.getDueDate().toString(),
                                i.getCustomer().getName(), i.getTaxableAmount().toPlainString(),
                                i.getCgstAmount().toPlainString(), i.getSgstAmount().toPlainString(),
                                i.getIgstAmount().toPlainString(), i.getTotalAmount().toPlainString(),
                                i.getPaidAmount().toPlainString()))
                        .toList();
            }
            case "receivables-ageing" -> {
                title = "Receivables Ageing";
                headers = List.of("Customer Code", "Customer Name", "Not Due", "1-30d", "31-60d", "61-90d", "90+d", "Total Due");
                rows = receivablesService.getReceivablesAgeing().stream()
                        .map(a -> List.of(a.customerCode(), a.customerName(), a.currentNotDue().toPlainString(),
                                a.days1To30().toPlainString(), a.days31To60().toPlainString(),
                                a.days61To90().toPlainString(), a.daysOver90().toPlainString(),
                                a.totalOutstanding().toPlainString()))
                        .toList();
            }
            case "yield-wastage", "stock-valuation", "gst-sales" -> {
                var rpt = dashboardService.getReport(res);
                title = rpt.title();
                headers = rpt.columns();
                rows = rpt.rows();
            }
            default -> throw new DomainException.ResourceNotFoundException("Unsupported export resource: " + resource);
        }

        return render(res, title, headers, rows, fmt);
    }

    public ExportPayload render(String baseName, String title, List<String> headers, List<List<String>> rows, String format) {
        return switch (format.toLowerCase(Locale.ROOT)) {
            case "xlsx" -> new ExportPayload(
                    baseName + ".xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    toXlsx(title, headers, rows));
            case "csv" -> new ExportPayload(
                    baseName + ".csv",
                    "text/csv; charset=utf-8",
                    toCsv(headers, rows));
            case "pdf" -> new ExportPayload(
                    baseName + ".pdf",
                    "application/pdf",
                    toPdf(title, headers, rows));
            default -> throw new DomainException.BusinessRuleViolationException("Unsupported export format: " + format);
        };
    }

    public static byte[] toXlsx(String sheetName, List<String> headers, List<List<String>> rows) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(sheetName.replaceAll("[\\\\/?*\\[\\]]", " ").trim());
            CellStyle headerStyle = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font bold = wb.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);

            Row headerRow = sheet.createRow(0);
            for (int c = 0; c < headers.size(); c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(headers.get(c));
                cell.setCellStyle(headerStyle);
            }
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<String> vals = rows.get(r);
                for (int c = 0; c < vals.size(); c++) {
                    row.createCell(c).setCellValue(vals.get(c));
                }
            }
            for (int c = 0; c < headers.size(); c++) {
                sheet.autoSizeColumn(c);
            }
            wb.write(baos);
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate XLSX export", ex);
        }
    }

    public static byte[] toCsv(List<String> headers, List<List<String>> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append(csvRow(headers)).append('\n');
        for (List<String> row : rows) {
            sb.append(csvRow(row)).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String csvRow(List<String> cols) {
        return cols.stream()
                .map(v -> {
                    String s = v == null ? "" : v;
                    if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
                        return "\"" + s.replace("\"", "\"\"") + "\"";
                    }
                    return s;
                })
                .reduce((a, b) -> a + "," + b)
                .orElse("");
    }

    public static byte[] toPdf(String title, List<String> headers, List<List<String>> rows) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 24, 24, 24, 24);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);
            Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8);

            doc.add(new Paragraph(title, titleFont));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(headers.size());
            table.setWidthPercentage(100);
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, headerFont));
                cell.setBackgroundColor(new Color(238, 242, 246));
                cell.setPadding(4);
                table.addCell(cell);
            }
            for (List<String> row : rows) {
                for (String val : row) {
                    PdfPCell cell = new PdfPCell(new Phrase(val != null ? val : "", cellFont));
                    cell.setPadding(4);
                    table.addCell(cell);
                }
            }
            doc.add(table);
            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate PDF export", ex);
        }
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }
}
