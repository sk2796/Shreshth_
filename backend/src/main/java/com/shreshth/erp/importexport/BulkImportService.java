package com.shreshth.erp.importexport;

import com.shreshth.erp.audit.AuditAction;
import com.shreshth.erp.audit.AuditService;
import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Customer;
import com.shreshth.erp.masters.entity.CustomerCategory;
import com.shreshth.erp.masters.entity.Farmer;
import com.shreshth.erp.masters.entity.VendorType;
import com.shreshth.erp.masters.repository.CustomerRepository;
import com.shreshth.erp.masters.repository.FarmerRepository;
import com.shreshth.erp.tenant.TenantContext;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Template generator and row-level validated Excel (.xlsx) / CSV bulk importer.
 */
@Service
public class BulkImportService {

    public record ImportErrorRow(int rowNumber, String identifier, String error) {}

    public record ImportResultDto(
            String entity,
            int totalRows,
            int importedCount,
            int failedCount,
            List<ImportErrorRow> errors
    ) {}

    private final FarmerRepository farmerRepository;
    private final CustomerRepository customerRepository;
    private final AuditService auditService;
    private final TabularExportService exportService;

    public BulkImportService(
            FarmerRepository farmerRepository,
            CustomerRepository customerRepository,
            AuditService auditService,
            TabularExportService exportService
    ) {
        this.farmerRepository = farmerRepository;
        this.customerRepository = customerRepository;
        this.auditService = auditService;
        this.exportService = exportService;
    }

    public TabularExportService.ExportPayload generateTemplate(String entity, String format) {
        return switch (entity.toLowerCase(Locale.ROOT)) {
            case "farmers" -> exportService.render(
                    "farmers_template",
                    "Farmers Template",
                    List.of("code", "name", "vendor_type", "phone", "gstin", "state", "opening_balance"),
                    List.of(List.of("FRM-101", "Mahesh Patel", "FARMER", "9826012345", "", "Madhya Pradesh", "0.00")),
                    format);
            case "customers" -> exportService.render(
                    "customers_template",
                    "Customers Template",
                    List.of("code", "name", "customer_category", "phone", "gstin", "state_code", "credit_limit", "payment_terms_days"),
                    List.of(List.of("CUST-101", "Ujjain Agro Mart", "WHOLESALE", "9826098765", "23AAACU1234D1Z5", "23", "250000.00", "15")),
                    format);
            default -> throw new DomainException.ResourceNotFoundException("Unsupported import template: " + entity);
        };
    }

    @Transactional
    public ImportResultDto importFile(String entity, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new DomainException.BusinessRuleViolationException("Import file is empty");
        }
        List<List<String>> rows = parseRows(file);
        if (rows.size() <= 1) {
            throw new DomainException.BusinessRuleViolationException("Import file contains no data rows");
        }

        UUID tenantId = TenantContext.getRequiredTenantId();
        String target = entity.toLowerCase(Locale.ROOT);
        List<ImportErrorRow> errors = new ArrayList<>();
        int imported = 0;

        for (int i = 1; i < rows.size(); i++) {
            int rowNum = i + 1;
            List<String> cols = rows.get(i);
            String code = col(cols, 0);
            try {
                if ("farmers".equals(target)) {
                    importFarmerRow(tenantId, cols);
                } else if ("customers".equals(target)) {
                    importCustomerRow(tenantId, cols);
                } else {
                    throw new DomainException.ResourceNotFoundException("Unsupported import entity: " + entity);
                }
                imported++;
            } catch (Exception ex) {
                errors.add(new ImportErrorRow(rowNum, code.isBlank() ? "Row " + rowNum : code, ex.getMessage()));
            }
        }

        ImportResultDto result = new ImportResultDto(target, rows.size() - 1, imported, errors.size(), errors);
        auditService.record("BulkImport", target, AuditAction.CREATE, null, result,
                "Imported " + imported + "/" + (rows.size() - 1) + " " + target + " rows");
        return result;
    }

    private void importFarmerRow(UUID tenantId, List<String> cols) {
        String code = requireCol(cols, 0, "code");
        String name = requireCol(cols, 1, "name");
        if (farmerRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new IllegalArgumentException("Duplicate vendor/farmer code: " + code);
        }
        VendorType vType = col(cols, 2).isBlank() ? VendorType.FARMER : VendorType.valueOf(col(cols, 2).toUpperCase(Locale.ROOT));
        String phone = requireCol(cols, 3, "phone");
        String gstin = col(cols, 4);
        String state = col(cols, 5);
        BigDecimal opening = col(cols, 6).isBlank() ? BigDecimal.ZERO : ScaleConstants.money(new BigDecimal(col(cols, 6)));

        Farmer f = new Farmer();
        f.setTenantId(tenantId);
        f.setCode(code);
        f.setName(name);
        f.setVendorType(vType);
        f.setPhone(phone);
        f.setGstin(gstin.isBlank() ? null : gstin);
        f.setState(state.isBlank() ? null : state);
        f.setOpeningBalance(opening);
        f.setActive(true);
        farmerRepository.save(f);
    }

    private void importCustomerRow(UUID tenantId, List<String> cols) {
        String code = requireCol(cols, 0, "code");
        String name = requireCol(cols, 1, "name");
        if (customerRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, code)) {
            throw new IllegalArgumentException("Duplicate customer code: " + code);
        }
        CustomerCategory cat = col(cols, 2).isBlank() ? CustomerCategory.WHOLESALE : CustomerCategory.valueOf(col(cols, 2).toUpperCase(Locale.ROOT));
        String phone = col(cols, 3);
        String gstin = col(cols, 4);
        String stateCode = col(cols, 5);
        BigDecimal creditLimit = col(cols, 6).isBlank() ? BigDecimal.ZERO : ScaleConstants.money(new BigDecimal(col(cols, 6)));
        if (creditLimit.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("credit_limit cannot be negative");
        }
        int terms = col(cols, 7).isBlank() ? 15 : Integer.parseInt(col(cols, 7));

        Customer c = new Customer();
        c.setTenantId(tenantId);
        c.setCode(code);
        c.setName(name);
        c.setCustomerCategory(cat);
        c.setPhone(phone.isBlank() ? null : phone);
        c.setGstin(gstin.isBlank() ? null : gstin);
        c.setStateCode(stateCode.isBlank() ? null : stateCode);
        c.setCreditLimit(creditLimit);
        c.setPaymentTermsDays(terms);
        c.setActive(true);
        customerRepository.save(c);
    }

    public static List<List<String>> parseRows(MultipartFile file) {
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase(Locale.ROOT) : "";
        if (filename.endsWith(".csv")) {
            return parseCsv(file);
        }
        return parseXlsx(file);
    }

    private static List<List<String>> parseCsv(MultipartFile file) {
        List<List<String>> out = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                out.add(splitCsvLine(line));
            }
            return out;
        } catch (Exception ex) {
            throw new DomainException.BusinessRuleViolationException("Failed to read CSV file: " + ex.getMessage());
        }
    }

    static List<String> splitCsvLine(String line) {
        List<String> cols = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                cols.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        cols.add(cur.toString().trim());
        return cols;
    }

    private static List<List<String>> parseXlsx(MultipartFile file) {
        List<List<String>> out = new ArrayList<>();
        DataFormatter fmt = new DataFormatter();
        try (Workbook wb = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = wb.getSheetAt(0);
            for (Row row : sheet) {
                List<String> cols = new ArrayList<>();
                short last = row.getLastCellNum();
                for (int c = 0; c < last; c++) {
                    cols.add(fmt.formatCellValue(row.getCell(c)).trim());
                }
                if (cols.stream().anyMatch(s -> !s.isBlank())) {
                    out.add(cols);
                }
            }
            return out;
        } catch (Exception ex) {
            throw new DomainException.BusinessRuleViolationException("Failed to read Excel file: " + ex.getMessage());
        }
    }

    private static String col(List<String> cols, int idx) {
        return idx < cols.size() && cols.get(idx) != null ? cols.get(idx).trim() : "";
    }

    private static String requireCol(List<String> cols, int idx, String name) {
        String val = col(cols, idx);
        if (val.isBlank()) {
            throw new IllegalArgumentException("Missing required column: " + name);
        }
        return val;
    }
}
