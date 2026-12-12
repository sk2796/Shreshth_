package com.shreshth.erp;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.approvals.ApprovalService;
import com.shreshth.erp.approvals.ApprovalType;
import com.shreshth.erp.auth.AuthDtos;
import com.shreshth.erp.auth.Role;
import com.shreshth.erp.auth.User;
import com.shreshth.erp.auth.UserRepository;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.inventory.InventoryDtos;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.QualityStatus;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.jobwork.JobWorkDtos;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.ProductCategory;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.production.ProductionDtos;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class ProductionAndJobWorkIntegrationTest {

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
    private UUID tenantBId;

    @BeforeEach
    void setUp() {
        client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(_ -> true, (_, _) -> {})
                .build();

        if (tenantRepository.findByCodeIgnoreCase("MFG_A").isEmpty()) {
            Tenant a = new Tenant();
            a.setCode("MFG_A");
            a.setName("Mill Mfg A");
            a.setExpectedYieldMin(new BigDecimal("96.000"));
            a.setExpectedYieldMax(new BigDecimal("98.000"));
            a = tenantRepository.save(a);
            tenantAId = a.getId();

            Tenant b = new Tenant();
            b.setCode("MFG_B");
            b.setName("Mill Mfg B");
            b = tenantRepository.save(b);
            tenantBId = b.getId();

            String hash = passwordEncoder.encode("StrongPass@123");
            createUser(tenantAId, "admin_a", Role.ADMIN, hash);
            createUser(tenantAId, "prod_a", Role.PRODUCTION, hash);
            createUser(tenantBId, "admin_b", Role.ADMIN, hash);
        } else {
            tenantAId = tenantRepository.findByCodeIgnoreCase("MFG_A").orElseThrow().getId();
            tenantBId = tenantRepository.findByCodeIgnoreCase("MFG_B").orElseThrow().getId();
        }
    }

    private void createUser(UUID tenantId, String username, Role role, String hash) {
        User u = new User();
        u.setTenantId(tenantId);
        u.setUsername(username);
        u.setEmail(username + "@mfg.local");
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
    void verifiesMassBalanceImmutabilityYieldAlertsAndOutsourcedJobWorkReconciliation() {
        String adminA = login("MFG_A", "admin_a");
        String prodA = login("MFG_A", "prod_a");
        String adminB = login("MFG_B", "admin_b");

        // Setup masters
        var unitKg = post("/api/v1/masters/units", adminA,
                new MasterDtos.UnitRequest("KG", "Kilogram", new BigDecimal("1.000"), true),
                MasterDtos.UnitDto.class);
        var tax0 = post("/api/v1/masters/tax-rates", adminA,
                new MasterDtos.TaxRateRequest("GST0", "Exempt", "1001",
                        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, true),
                MasterDtos.TaxRateDto.class);
        var whRaw = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-RAW", "Raw Silo", WarehouseType.RAW_GRAIN, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var whBulk = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-BULK", "Bulk Hopper", WarehouseType.BULK_FLOUR, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var whBran = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-BRAN", "Bran Shed", WarehouseType.BYPRODUCT, null, new BigDecimal("10000.000"), true),
                MasterDtos.WarehouseDto.class);
        var whJw = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-JW", "Job Worker Virtual", WarehouseType.VIRTUAL_JOB_WORKER, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var jobWorker = post("/api/v1/masters/farmers", adminA,
                new MasterDtos.FarmerRequest("JW-01", "Mahakal Millers", "9826000099", null, null, "MP", null, null, null, null, BigDecimal.ZERO, true),
                MasterDtos.FarmerDto.class);

        var pWheat = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("WHEAT", "Raw Wheat", ProductCategory.RAW_WHEAT, "1001", tax0.id(), unitKg.id(), null, true, null, 365, null),
                MasterDtos.ProductDto.class);
        var pAtta = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("ATTA-BLK", "Bulk Atta", ProductCategory.BULK_FLOUR, "1101", tax0.id(), unitKg.id(), null, true, null, 90, null),
                MasterDtos.ProductDto.class);
        var pBran = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("BRAN", "Wheat Bran", ProductCategory.BYPRODUCT_BRAN, "2302", tax0.id(), unitKg.id(), null, true, null, 60, null),
                MasterDtos.ProductDto.class);

        var skuWheat = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(pWheat.id(), unitKg.id(), "WHT-KG", "Raw Wheat (kg)",
                        new BigDecimal("1.000"), new BigDecimal("30.00"), new BigDecimal("28.00"),
                        new BigDecimal("100.000"), null, true, 365, null),
                MasterDtos.SkuDto.class);
        var skuAtta = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(pAtta.id(), unitKg.id(), "ATTA-BLK-KG", "Bulk Atta (kg)",
                        new BigDecimal("1.000"), new BigDecimal("40.00"), new BigDecimal("36.00"),
                        new BigDecimal("100.000"), null, true, 90, null),
                MasterDtos.SkuDto.class);
        var skuBran = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(pBran.id(), unitKg.id(), "BRAN-KG", "Wheat Bran (kg)",
                        new BigDecimal("1.000"), new BigDecimal("25.00"), new BigDecimal("22.00"),
                        new BigDecimal("50.000"), null, true, 60, null),
                MasterDtos.SkuDto.class);

        LocalDate today = LocalDate.now();
        // Seed 1200 kg raw wheat @ Rs 30/kg
        TenantContext.setTenantId(tenantAId);
        try {
            inventoryService.receiveBatchByIds(
                    "LOT-WHT-01", skuWheat.id(), whRaw.id(), null, "OpeningStock", null,
                    today, null, null, new BigDecimal("1200.000"), 0, new BigDecimal("30.00"),
                    new BigDecimal("11.000"), QualityStatus.RELEASED, StockTxType.OPENING, "Initial wheat");
        } finally {
            TenantContext.clear();
        }

        // 1. In-house batch: 500 kg -> reject output > input -> close with 485 kg flour + 10 kg bran = 5 kg wastage (97%)
        var batch1 = post("/api/v1/production/orders", prodA,
                new ProductionDtos.CreateProductionOrderRequest(
                        "MILL-2026-01", today, null, skuWheat.id(), skuAtta.id(), skuBran.id(),
                        whRaw.id(), whBulk.id(), whBran.id(), "Chakki-1", "Ramesh",
                        new BigDecimal("500.000"), "Standard milling"),
                ProductionDtos.ProductionOrderDto.class);

        var issued1 = post("/api/v1/production/orders/" + batch1.id() + "/issue", prodA,
                new ProductionDtos.IssueMaterialRequest(today, new BigDecimal("500.000"), "FIFO issue"),
                ProductionDtos.ProductionOrderDto.class);
        assertThat(issued1.status()).isEqualTo("ISSUED");
        assertThat(issued1.rawMaterialCost()).isEqualByComparingTo("15000.00");

        // Attempt output > input -> 422
        ResponseEntity<String> invalidClose = client.post()
                .uri("/api/v1/production/orders/" + batch1.id() + "/close")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + prodA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ProductionDtos.CloseBatchRequest(
                        new BigDecimal("495.000"), new BigDecimal("10.000"),
                        new BigDecimal("500.00"), new BigDecimal("500.00"), null, null))
                .retrieve()
                .toEntity(String.class);
        assertThat(invalidClose.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        var closed1 = post("/api/v1/production/orders/" + batch1.id() + "/close", prodA,
                new ProductionDtos.CloseBatchRequest(
                        new BigDecimal("485.000"), new BigDecimal("10.000"),
                        new BigDecimal("600.00"), new BigDecimal("400.00"), today.plusDays(90), "Closed OK"),
                ProductionDtos.ProductionOrderDto.class);
        assertThat(closed1.status()).isEqualTo("CLOSED");
        assertThat(closed1.wastageKg()).isEqualByComparingTo("5.000");
        assertThat(closed1.yieldPercent()).isEqualByComparingTo("97.000");
        assertThat(closed1.yieldAlert()).isFalse();
        assertThat(closed1.totalWipCost()).isEqualByComparingTo("16000.00"); // 15000 + 600 + 400

        // Closed batch is immutable: trying to issue more material or close again -> 422
        ResponseEntity<String> mutateClosed = client.post()
                .uri("/api/v1/production/orders/" + batch1.id() + "/issue")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + prodA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ProductionDtos.IssueMaterialRequest(today, new BigDecimal("10.000"), "Should fail"))
                .retrieve()
                .toEntity(String.class);
        assertThat(mutateClosed.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        // Post an adjustment entry on closed batch (+2 kg flour recovered from hopper) -> effective flour = 487, wastage = 3
        var adjusted1 = post("/api/v1/production/orders/" + batch1.id() + "/adjustments", prodA,
                new ProductionDtos.ProductionAdjustmentRequest(today, new BigDecimal("2.000"), BigDecimal.ZERO, "Hopper sweepings"),
                ProductionDtos.ProductionOrderDto.class);
        assertThat(adjusted1.flourOutputKg()).isEqualByComparingTo("485.000"); // Original immutable
        assertThat(adjusted1.effectiveFlourKg()).isEqualByComparingTo("487.000");
        assertThat(adjusted1.effectiveWastageKg()).isEqualByComparingTo("3.000");
        assertThat(adjusted1.effectiveYieldPercent()).isEqualByComparingTo("97.400");

        // 2. Low-yield batch (200 kg -> 180 kg = 90.000% yield) -> triggers yieldAlert + ApprovalLog!
        var batch2 = post("/api/v1/production/orders", prodA,
                new ProductionDtos.CreateProductionOrderRequest(
                        "MILL-2026-02", today, null, skuWheat.id(), skuAtta.id(), skuBran.id(),
                        whRaw.id(), whBulk.id(), whBran.id(), "Chakki-2", "Ramesh",
                        new BigDecimal("200.000"), "Low yield test"),
                ProductionDtos.ProductionOrderDto.class);
        post("/api/v1/production/orders/" + batch2.id() + "/issue", prodA,
                new ProductionDtos.IssueMaterialRequest(today, new BigDecimal("200.000"), null),
                ProductionDtos.ProductionOrderDto.class);
        var closed2 = post("/api/v1/production/orders/" + batch2.id() + "/close", prodA,
                new ProductionDtos.CloseBatchRequest(
                        new BigDecimal("180.000"), new BigDecimal("5.000"),
                        BigDecimal.ZERO, BigDecimal.ZERO, null, "High moisture loss"),
                ProductionDtos.ProductionOrderDto.class);
        assertThat(closed2.yieldAlert()).isTrue();
        assertThat(closed2.yieldPercent()).isEqualByComparingTo("90.000");

        var approvals = client.get()
                .uri("/api/v1/approvals?type=PRODUCTION_LOSS_OVERRIDE")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<PageResponse<ApprovalService.ApprovalLogDto>>() {});
        assertThat(approvals.getBody().content())
                .anyMatch(a -> a.referenceId().equals(batch2.id()) && a.approvalType() == ApprovalType.PRODUCTION_LOSS_OVERRIDE);

        // 3. Outsourced Job-Work: send remaining 500 kg -> virtual warehouse -> receive 485 kg + 5 kg scrap + 10 kg loss @ Rs 4/kg
        var jw = post("/api/v1/jobwork/orders", prodA,
                new JobWorkDtos.CreateJobWorkOrderRequest(
                        today, today.plusDays(3), jobWorker.id(), whJw.id(),
                        skuWheat.id(), skuAtta.id(), skuBran.id(),
                        new BigDecimal("500.000"), new BigDecimal("4.00"), "Outsourced batch"),
                JobWorkDtos.JobWorkOrderDto.class);
        var jwIssued = post("/api/v1/jobwork/orders/" + jw.id() + "/issue", prodA,
                new JobWorkDtos.IssueToJobWorkerRequest(today, whRaw.id(), new BigDecimal("500.000")),
                JobWorkDtos.JobWorkOrderDto.class);
        assertThat(jwIssued.balanceAtJobWorkerKg()).isEqualByComparingTo("500.000");

        var jwReceived = post("/api/v1/jobwork/orders/" + jw.id() + "/receive", prodA,
                new JobWorkDtos.ReceiveFromJobWorkerRequest(
                        today, whBulk.id(), whBran.id(),
                        new BigDecimal("485.000"), new BigDecimal("5.000"), BigDecimal.ZERO,
                        null, true, null, "PASSED", today.plusDays(90), "Reconciled"),
                JobWorkDtos.JobWorkOrderDto.class);
        assertThat(jwReceived.status()).isEqualTo("RECONCILED");
        assertThat(jwReceived.processLossKg()).isEqualByComparingTo("10.000");
        assertThat(jwReceived.balanceAtJobWorkerKg()).isEqualByComparingTo("0.000");
        assertThat(jwReceived.totalCharges()).isEqualByComparingTo("1940.00"); // 485 * 4

        // Check Trial Balance remains strictly balanced across all WIP & Job-Work postings!
        var tb = client.get()
                .uri("/api/v1/accounting/trial-balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<List<AccountingDtos.TrialBalanceRow>>() {});
        BigDecimal dr = tb.getBody().stream().map(AccountingDtos.TrialBalanceRow::totalDebit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cr = tb.getBody().stream().map(AccountingDtos.TrialBalanceRow::totalCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(dr).isEqualByComparingTo(cr);

        // 4. Tenant B isolation check
        ResponseEntity<PageResponse<ProductionDtos.ProductionOrderDto>> prodListB = client.get()
                .uri("/api/v1/production/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminB)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(prodListB.getBody().content()).isEmpty();

        ResponseEntity<String> directProdB = client.get()
                .uri("/api/v1/production/orders/" + batch1.id())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminB)
                .retrieve()
                .toEntity(String.class);
        assertThat(directProdB.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    private <T> T post(String uri, String token, Object body, Class<T> responseType) {
        ResponseEntity<T> resp = client.post()
                .uri(uri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toEntity(responseType);
        assertThat(resp.getStatusCode().is2xxSuccessful())
                .as("POST %s failed with %s", uri, resp.getStatusCode())
                .isTrue();
        return resp.getBody();
    }
}
