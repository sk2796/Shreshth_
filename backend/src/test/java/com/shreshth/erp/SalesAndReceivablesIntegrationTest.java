package com.shreshth.erp;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.auth.AuthDtos;
import com.shreshth.erp.auth.Role;
import com.shreshth.erp.auth.User;
import com.shreshth.erp.auth.UserRepository;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.QualityStatus;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.CustomerCategory;
import com.shreshth.erp.masters.entity.ProductCategory;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.sales.dto.SalesDtos;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantContext;
import com.shreshth.erp.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class SalesAndReceivablesIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @LocalServerPort
    private int port;

    @Autowired
    private TenantRepository tenantRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private InventoryService inventoryService;

    private RestClient client;
    private UUID tenantAId;

    @BeforeEach
    void setUp() {
        client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(_ -> true, (_, _) -> {})
                .build();

        if (tenantRepository.findByCodeIgnoreCase("SLS_A").isEmpty()) {
            Tenant a = new Tenant();
            a.setCode("SLS_A");
            a.setName("Shreshth Sales Test");
            a.setGstin("23AABCS1429B1Z5");
            a.setStateCode("23");
            a = tenantRepository.save(a);
            tenantAId = a.getId();

            Tenant b = new Tenant();
            b.setCode("SLS_B");
            b.setName("Other Mill Sales");
            b.setStateCode("27");
            b = tenantRepository.save(b);

            String hash = passwordEncoder.encode("StrongPass@123");
            createUser(tenantAId, "admin_a", Role.ADMIN, hash);
            createUser(tenantAId, "sales_a", Role.SALES, hash);
            createUser(b.getId(), "admin_b", Role.ADMIN, hash);
        } else {
            tenantAId = tenantRepository.findByCodeIgnoreCase("SLS_A").orElseThrow().getId();
        }
    }

    private void createUser(UUID tenantId, String username, Role role, String hash) {
        User u = new User();
        u.setTenantId(tenantId);
        u.setUsername(username);
        u.setEmail(username + "@sls.local");
        u.setFullName(username);
        u.setPasswordHash(hash);
        u.setRole(role);
        u.setActive(true);
        userRepository.save(u);
    }

    private String login(String tenantCode, String username) {
        ResponseEntity<AuthDtos.AuthResponse> resp = client.post()
                .uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new AuthDtos.LoginRequest(tenantCode, username, "StrongPass@123"))
                .retrieve()
                .toEntity(AuthDtos.AuthResponse.class);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        return resp.getBody().accessToken();
    }

    @Test
    void verifiesFefoDispatchHoldBlockingCreditLimitGstPdfReturnsAndAgeing() {
        String adminA = login("SLS_A", "admin_a");
        String salesA = login("SLS_A", "sales_a");
        String adminB = login("SLS_B", "admin_b");

        var unit5kg = post("/api/v1/masters/units", adminA,
                new MasterDtos.UnitRequest("PACK5", "5 kg Pack", new BigDecimal("5.000"), true),
                MasterDtos.UnitDto.class);
        var tax5 = post("/api/v1/masters/tax-rates", adminA,
                new MasterDtos.TaxRateRequest("GST5", "5% Atta", "1101",
                        new BigDecimal("2.500"), new BigDecimal("2.500"), new BigDecimal("5.000"), true),
                MasterDtos.TaxRateDto.class);
        var whFg = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-FG", "FG Store", WarehouseType.FINISHED_GOODS, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);

        var pAtta = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("ATTA-RET", "Chakki Atta", ProductCategory.RETAIL_PACK, "1101", tax5.id(), unit5kg.id(), null, true, null, 120, null),
                MasterDtos.ProductDto.class);
        var skuAtta5 = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(pAtta.id(), unit5kg.id(), "ATTA-5KG", "Shreshth Atta 5kg",
                        new BigDecimal("5.000"), new BigDecimal("225.00"), new BigDecimal("200.00"),
                        new BigDecimal("50.000"), null, true, 120, null),
                MasterDtos.SkuDto.class);

        // Intra-state customer with tight credit limit Rs 5,000 and inter-state customer (MH = 27)
        var custMp = post("/api/v1/masters/customers", adminA,
                new MasterDtos.CustomerRequest("CUST-MP", "Bhopal Traders", "Bhopal Traders",
                        "23AABCB1234D1Z9", "23", "9826011223", null, "Bhopal", "Bhopal",
                        new BigDecimal("5000.00"), 15, BigDecimal.ZERO, true, CustomerCategory.WHOLESALE, "Bhopal"),
                MasterDtos.CustomerDto.class);
        var custMh = post("/api/v1/masters/customers", adminA,
                new MasterDtos.CustomerRequest("CUST-MH", "Nagpur Mart", "Nagpur Mart",
                        "27AABCN1234D1Z1", "27", "9823011223", null, "Nagpur", "Nagpur",
                        new BigDecimal("50000.00"), 30, BigDecimal.ZERO, true, CustomerCategory.DISTRIBUTOR, "Nagpur"),
                MasterDtos.CustomerDto.class);

        LocalDate today = LocalDate.now();
        TenantContext.setTenantId(tenantAId);
        try {
            // Seed HOLD batch first (earlier date) -> MUST be skipped/blocked for dispatch!
            inventoryService.receiveBatchByIds(
                    "FG-HOLD-01", skuAtta5.id(), whFg.id(), null, "PackingOrder", null,
                    today.minusDays(5), today.minusDays(5), today.plusDays(10),
                    new BigDecimal("250.000"), 50, new BigDecimal("34.00"), null,
                    QualityStatus.HOLD, StockTxType.PACKAGING_OUTPUT, "Hold batch");
            // Seed RELEASED FEFO batch expiring in 30 days
            inventoryService.receiveBatchByIds(
                    "FG-FEFO-01", skuAtta5.id(), whFg.id(), null, "PackingOrder", null,
                    today.minusDays(2), today.minusDays(2), today.plusDays(30),
                    new BigDecimal("150.000"), 30, new BigDecimal("35.00"), null,
                    QualityStatus.RELEASED, StockTxType.PACKAGING_OUTPUT, "FEFO earliest");
            // Seed RELEASED batch expiring in 100 days
            inventoryService.receiveBatchByIds(
                    "FG-FEFO-02", skuAtta5.id(), whFg.id(), null, "PackingOrder", null,
                    today.minusDays(1), today.minusDays(1), today.plusDays(100),
                    new BigDecimal("200.000"), 40, new BigDecimal("36.00"), null,
                    QualityStatus.RELEASED, StockTxType.PACKAGING_OUTPUT, "Later expiry");
        } finally {
            TenantContext.clear();
        }

        // 1. HOLD batch cannot cover 75 packs (only 70 RELEASED packs exist across FEFO-01 + FEFO-02) -> 422
        ResponseEntity<String> holdFail = client.post()
                .uri("/api/v1/sales/challans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new SalesDtos.CreateDeliveryChallanRequest(
                        today, custMp.id(), null, whFg.id(), "MP-04-1111", null, null, null, null,
                        List.of(new SalesDtos.DispatchLineRequest(null, skuAtta5.id(), 75))))
                .retrieve()
                .toEntity(String.class);
        assertThat(holdFail.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        // 2. Sales Order exceeding credit limit (40 packs * Rs 200 + 5% = Rs 8,400 > Rs 5,000 limit) -> CREDIT_HOLD
        var so = post("/api/v1/sales/orders", salesA,
                new SalesDtos.CreateSalesOrderRequest(
                        today, today.plusDays(1), custMp.id(), null, null, whFg.id(), "Credit test",
                        List.of(new SalesDtos.SalesLineRequest(skuAtta5.id(), 40, new BigDecimal("200.00"), BigDecimal.ZERO, tax5.id()))),
                SalesDtos.SalesOrderDto.class);
        assertThat(so.status()).isEqualTo("CREDIT_HOLD");
        assertThat(so.creditOverridePending()).isTrue();

        // Dispatch before credit approval must fail (422)
        ResponseEntity<String> blockedDispatch = client.post()
                .uri("/api/v1/sales/challans")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new SalesDtos.CreateDeliveryChallanRequest(
                        today, custMp.id(), so.id(), whFg.id(), "MP-04-1111", null, null, null, null,
                        List.of(new SalesDtos.DispatchLineRequest(so.lines().getFirst().id(), skuAtta5.id(), 40))))
                .retrieve()
                .toEntity(String.class);
        assertThat(blockedDispatch.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        // Admin approves credit override -> dispatch succeeds via FEFO (30 from FG-FEFO-01 + 10 from FG-FEFO-02)
        var approvedSo = post("/api/v1/sales/orders/" + so.id() + "/approve-credit", adminA, null, SalesDtos.SalesOrderDto.class);
        assertThat(approvedSo.status()).isEqualTo("CONFIRMED");

        var challan = post("/api/v1/sales/challans", salesA,
                new SalesDtos.CreateDeliveryChallanRequest(
                        today, custMp.id(), so.id(), whFg.id(), "MP-04-1111", "Malwa Logistics", "LR-1", null, null,
                        List.of(new SalesDtos.DispatchLineRequest(so.lines().getFirst().id(), skuAtta5.id(), 40))),
                SalesDtos.DeliveryChallanDto.class);
        assertThat(challan.lines().getFirst().batchNumber()).isEqualTo("FG-FEFO-01");
        assertThat(challan.lines()).hasSize(2);

        // 3. GST Intra-State Tax Invoice + PDF verification
        var invMp = post("/api/v1/sales/invoices", salesA,
                new SalesDtos.CreateSalesInvoiceRequest(today, today.plusDays(15), custMp.id(), so.id(), challan.id(), null, null),
                SalesDtos.SalesInvoiceDto.class);
        assertThat(invMp.interState()).isFalse();
        assertThat(invMp.cgstAmount()).isEqualByComparingTo("200.00");
        assertThat(invMp.sgstAmount()).isEqualByComparingTo("200.00");
        assertThat(invMp.igstAmount()).isEqualByComparingTo("0.00");
        assertThat(invMp.totalAmount()).isEqualByComparingTo("8400.00");

        ResponseEntity<byte[]> pdfResp = client.get()
                .uri("/api/v1/sales/invoices/" + invMp.id() + "/pdf")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesA)
                .retrieve()
                .toEntity(byte[].class);
        assertThat(pdfResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new String(pdfResp.getBody(), 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");

        // 4. Inter-State Invoice (MP -> MH) -> IGST only
        var invMh = post("/api/v1/sales/invoices", salesA,
                new SalesDtos.CreateSalesInvoiceRequest(today.minusDays(40), today.minusDays(10), custMh.id(), null, null, "Interstate",
                        List.of(new SalesDtos.SalesInvoiceLineRequest(skuAtta5.id(), "FG-FEFO-02", 10, new BigDecimal("200.00"), BigDecimal.ZERO, tax5.id()))),
                SalesDtos.SalesInvoiceDto.class);
        assertThat(invMh.interState()).isTrue();
        assertThat(invMh.igstAmount()).isEqualByComparingTo("100.00");
        assertThat(invMh.cgstAmount()).isEqualByComparingTo("0.00");

        // 5. Credit Note + Partial Customer Receipt + Ageing + Customer Ledger
        post("/api/v1/sales/credit-notes", salesA,
                new SalesDtos.CreateCreditNoteRequest(today, custMp.id(), invMp.id(), "2 packs torn",
                        List.of(new SalesDtos.CreditNoteLineRequest(skuAtta5.id(), whFg.id(), "GOOD", 2, new BigDecimal("200.00"), tax5.id()))),
                SalesDtos.CreditNoteDto.class);

        post("/api/v1/sales/receipts", adminA,
                new SalesDtos.CustomerReceiptRequest(today, custMp.id(), "BANK", null, "UTR-1234",
                        new BigDecimal("4000.00"), true, "Part collection", null),
                SalesDtos.CustomerReceiptDto.class);

        var ledger = client.get()
                .uri("/api/v1/sales/customers/" + custMp.id() + "/ledger")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + salesA)
                .retrieve()
                .toEntity(SalesDtos.CustomerLedgerDto.class);
        // 8400 - 420 CN - 4000 receipt = 3980.00
        assertThat(ledger.getBody().currentOutstanding()).isEqualByComparingTo("3980.00");

        var ageing = client.get()
                .uri("/api/v1/sales/receivables/ageing")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<List<SalesDtos.AgeingBucketRow>>() {});
        assertThat(ageing.getBody()).anyMatch(a -> a.customerId().equals(custMh.id())
                && a.days1To30().compareTo(new BigDecimal("2100.00")) == 0);

        // 6. Trial Balance Dr == Cr
        var tb = client.get()
                .uri("/api/v1/accounting/trial-balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<List<AccountingDtos.TrialBalanceRow>>() {});
        BigDecimal dr = tb.getBody().stream().map(AccountingDtos.TrialBalanceRow::totalDebit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cr = tb.getBody().stream().map(AccountingDtos.TrialBalanceRow::totalCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(dr).isEqualByComparingTo(cr);

        // 7. Tenant B isolation
        ResponseEntity<PageResponse<SalesDtos.SalesOrderDto>> bOrders = client.get()
                .uri("/api/v1/sales/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminB)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(bOrders.getBody().content()).isEmpty();

        ResponseEntity<String> bPdf = client.get()
                .uri("/api/v1/sales/invoices/" + invMp.id() + "/pdf")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminB)
                .retrieve()
                .toEntity(String.class);
        assertThat(bPdf.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private <T> T post(String uri, String token, Object body, Class<T> responseType) {
        var spec = client.post()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (body != null) {
            spec = spec.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        ResponseEntity<T> resp = spec.retrieve().toEntity(responseType);
        assertThat(resp.getStatusCode().is2xxSuccessful())
                .withFailMessage("POST %s failed with %s", uri, resp.getStatusCode())
                .isTrue();
        return resp.getBody();
    }
}
