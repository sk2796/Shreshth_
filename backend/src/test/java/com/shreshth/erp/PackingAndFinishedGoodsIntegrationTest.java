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
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.ProductCategory;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.packagingjobwork.PackagingJobWorkDtos;
import com.shreshth.erp.packing.BatchTraceabilityService;
import com.shreshth.erp.packing.PackingDtos;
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
class PackingAndFinishedGoodsIntegrationTest {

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

        if (tenantRepository.findByCodeIgnoreCase("PKG_A").isEmpty()) {
            Tenant a = new Tenant();
            a.setCode("PKG_A");
            a.setName("Mill Packing A");
            a = tenantRepository.save(a);
            tenantAId = a.getId();

            Tenant b = new Tenant();
            b.setCode("PKG_B");
            b.setName("Mill Packing B");
            b = tenantRepository.save(b);

            String hash = passwordEncoder.encode("StrongPass@123");
            createUser(tenantAId, "admin_a", Role.ADMIN, hash);
            createUser(tenantAId, "pack_a", Role.PACKAGING, hash);
            createUser(tenantAId, "prod_a", Role.PRODUCTION, hash);
            createUser(b.getId(), "admin_b", Role.ADMIN, hash);
        } else {
            tenantAId = tenantRepository.findByCodeIgnoreCase("PKG_A").orElseThrow().getId();
        }
    }

    private void createUser(UUID tenantId, String username, Role role, String hash) {
        User u = new User();
        u.setTenantId(tenantId);
        u.setUsername(username);
        u.setEmail(username + "@pkg.local");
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
    void verifiesInHousePackingOutsourcedPackingDualUnitFgAndTraceability() {
        String adminA = login("PKG_A", "admin_a");
        String packA = login("PKG_A", "pack_a");
        String prodA = login("PKG_A", "prod_a");
        String adminB = login("PKG_B", "admin_b");

        var unitKg = post("/api/v1/masters/units", adminA,
                new MasterDtos.UnitRequest("KG", "Kilogram", new BigDecimal("1.000"), true),
                MasterDtos.UnitDto.class);
        var unitPcs = post("/api/v1/masters/units", adminA,
                new MasterDtos.UnitRequest("PCS", "Pieces", new BigDecimal("1.000"), true),
                MasterDtos.UnitDto.class);
        var unit500g = post("/api/v1/masters/units", adminA,
                new MasterDtos.UnitRequest("G500", "500 g Pack", new BigDecimal("0.500"), true),
                MasterDtos.UnitDto.class);
        var tax5 = post("/api/v1/masters/tax-rates", adminA,
                new MasterDtos.TaxRateRequest("GST5", "5%", "1101",
                        new BigDecimal("2.500"), new BigDecimal("2.500"), new BigDecimal("5.000"), true),
                MasterDtos.TaxRateDto.class);

        var whRaw = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-RAW", "Raw", WarehouseType.RAW_GRAIN, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var whBulk = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-BULK", "Bulk", WarehouseType.BULK_FLOUR, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var whPkg = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-PKG", "Packaging", WarehouseType.PACKAGING_STORE, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var whFg = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-FG", "Finished Goods", WarehouseType.FINISHED_GOODS, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var whJw = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-JW", "Job Worker", WarehouseType.VIRTUAL_JOB_WORKER, null, new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var contractor = post("/api/v1/masters/farmers", adminA,
                new MasterDtos.FarmerRequest("PKG-CW-01", "Om Packaging Services", "9826000011", null, null, "MP", null, null, null, null, BigDecimal.ZERO, true),
                MasterDtos.FarmerDto.class);

        var pDal = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("DAL", "Chana Dal", ProductCategory.RAW_DAL, "0713", tax5.id(), unitKg.id(), null, true, null, 365, null),
                MasterDtos.ProductDto.class);
        var pBulkBesan = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("BESAN-BLK", "Bulk Besan", ProductCategory.BULK_FLOUR, "1106", tax5.id(), unitKg.id(), null, true, null, 120, null),
                MasterDtos.ProductDto.class);
        var pRetailBesan = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("BESAN-RET", "Shreshth Besan", ProductCategory.RETAIL_PACK, "1106", tax5.id(), unitKg.id(), null, true, null, 180, null),
                MasterDtos.ProductDto.class);
        var pPouch = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("POUCH", "500g Pouch", ProductCategory.PACKAGING_MATERIAL, "3923", tax5.id(), unitPcs.id(), null, true, null, null, null),
                MasterDtos.ProductDto.class);

        var skuDal = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(pDal.id(), unitKg.id(), "DAL-KG", "Chana Dal (kg)",
                        new BigDecimal("1.000"), new BigDecimal("80.00"), new BigDecimal("72.00"),
                        new BigDecimal("100.000"), null, true, 365, null),
                MasterDtos.SkuDto.class);
        var skuBulk = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(pBulkBesan.id(), unitKg.id(), "BESAN-BLK-KG", "Bulk Besan (kg)",
                        new BigDecimal("1.000"), new BigDecimal("90.00"), new BigDecimal("84.00"),
                        new BigDecimal("100.000"), null, true, 120, null),
                MasterDtos.SkuDto.class);
        var skuBesan500 = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(pRetailBesan.id(), unit500g.id(), "BESAN-500G", "Shreshth Besan 500g",
                        new BigDecimal("0.500"), new BigDecimal("55.00"), new BigDecimal("48.00"),
                        new BigDecimal("300.000"), null, true, 180, null),
                MasterDtos.SkuDto.class);
        var skuPouch = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(pPouch.id(), unitPcs.id(), "POUCH-500G", "500g Printed Pouch",
                        new BigDecimal("1.000"), new BigDecimal("2.50"), new BigDecimal("2.00"),
                        new BigDecimal("100.000"), null, true, null, null),
                MasterDtos.SkuDto.class);

        LocalDate today = LocalDate.now();
        TenantContext.setTenantId(tenantAId);
        try {
            inventoryService.receiveBatchByIds(
                    "LOT-DAL-01", skuDal.id(), whRaw.id(), null, "OpeningStock", null,
                    today, today, today.plusDays(300), new BigDecimal("600.000"), 0,
                    new BigDecimal("70.00"), new BigDecimal("10.000"), QualityStatus.RELEASED, StockTxType.OPENING, "Dal");
            inventoryService.receiveBatchByIds(
                    "LOT-POUCH-01", skuPouch.id(), whPkg.id(), null, "OpeningStock", null,
                    today, null, null, new BigDecimal("2000.000"), 0,
                    new BigDecimal("2.00"), null, QualityStatus.RELEASED, StockTxType.OPENING, "Pouches");
        } finally {
            TenantContext.clear();
        }

        // Mill 500 kg Dal -> 490 kg Bulk Besan
        var prod = post("/api/v1/production/orders", prodA,
                new ProductionDtos.CreateProductionOrderRequest(
                        "MILL-2026-B1", today, null, skuDal.id(), skuBulk.id(), null,
                        whRaw.id(), whBulk.id(), null, "Pulv-1", "Vikram", new BigDecimal("500.000"), null),
                ProductionDtos.ProductionOrderDto.class);
        post("/api/v1/production/orders/" + prod.id() + "/issue", prodA,
                new ProductionDtos.IssueMaterialRequest(today, new BigDecimal("500.000"), null),
                ProductionDtos.ProductionOrderDto.class);
        post("/api/v1/production/orders/" + prod.id() + "/close", prodA,
                new ProductionDtos.CloseBatchRequest(
                        new BigDecimal("490.000"), BigDecimal.ZERO, new BigDecimal("1000.00"), BigDecimal.ZERO, today.plusDays(120), null),
                ProductionDtos.ProductionOrderDto.class);

        // 1. In-house packing with 4% loss (> 1.5% triggers PACKAGING_LOSS_OVERRIDE) + HOLD then release
        var pack1 = post("/api/v1/packing/orders", packA,
                new PackingDtos.CreatePackingOrderRequest(
                        today, prod.id(), null, null,
                        skuBulk.id(), whBulk.id(), skuBesan500.id(), whFg.id(),
                        "Line-1", new BigDecimal("250.000"), null, "In-house batch 1"),
                PackingDtos.PackingOrderDto.class);
        var pack1Issued = post("/api/v1/packing/orders/" + pack1.id() + "/issue", packA,
                new PackingDtos.IssueToPackingRequest(
                        today, new BigDecimal("250.000"), null,
                        List.of(new PackingDtos.PackagingConsumableIssueRequest(skuPouch.id(), whPkg.id(), new BigDecimal("500.000")))),
                PackingDtos.PackingOrderDto.class);
        UUID issueLineId = pack1Issued.materialIssues().getFirst().id();

        // Silent pouch discrepancy must be rejected (422)
        ResponseEntity<String> invalidPouch = client.post()
                .uri("/api/v1/packing/orders/" + pack1.id() + "/reconcile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + packA)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new PackingDtos.ReconcilePackingRequest(
                        today, 480, BigDecimal.ZERO, new BigDecimal("250.00"),
                        today, today.plusDays(180), "HOLD",
                        List.of(new PackingDtos.PackagingConsumableReconcileRequest(
                                issueLineId, new BigDecimal("480.000"), new BigDecimal("10.000"), BigDecimal.ZERO)),
                        "Missing 10 pouches"))
                .retrieve()
                .toEntity(String.class);
        assertThat(invalidPouch.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);

        // Valid reconciliation: 480 good packs (240 kg), 10 kg loss (4.000% > 1.5%), 15 returned, 5 damaged
        var pack1Rec = post("/api/v1/packing/orders/" + pack1.id() + "/reconcile", packA,
                new PackingDtos.ReconcilePackingRequest(
                        today, 480, BigDecimal.ZERO, new BigDecimal("250.00"),
                        today, today.plusDays(180), "HOLD",
                        List.of(new PackingDtos.PackagingConsumableReconcileRequest(
                                issueLineId, new BigDecimal("480.000"), new BigDecimal("15.000"), new BigDecimal("5.000"))),
                        "Hopper change loss"),
                PackingDtos.PackingOrderDto.class);
        assertThat(pack1Rec.status()).isEqualTo("RECONCILED");
        assertThat(pack1Rec.packingLossKg()).isEqualByComparingTo("10.000");
        assertThat(pack1Rec.lossAlert()).isTrue();
        assertThat(pack1Rec.qualityStatus()).isEqualTo("HOLD");

        // Confirm approval log for PACKAGING_LOSS_OVERRIDE
        var approvals = client.get()
                .uri("/api/v1/approvals?type=PACKAGING_LOSS_OVERRIDE")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<PageResponse<ApprovalService.ApprovalLogDto>>() {});
        assertThat(approvals.getBody().content())
                .anyMatch(a -> a.referenceId().equals(pack1.id()) && a.approvalType() == ApprovalType.PACKAGING_LOSS_OVERRIDE);

        // On HOLD -> sellable releasedPacks = 0, holdPacks = 480
        var fgHoldView = client.get()
                .uri("/api/v1/inventory/finished-goods")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + packA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<List<InventoryDtos.FinishedGoodsStockRow>>() {});
        var besanRowBefore = fgHoldView.getBody().stream()
                .filter(r -> r.skuCode().equals("BESAN-500G")).findFirst().orElseThrow();
        assertThat(besanRowBefore.releasedPacks()).isEqualTo(0L);
        assertThat(besanRowBefore.holdPacks()).isEqualTo(480L);

        // Release QC -> now 480 sellable packs (240.000 kg)
        post("/api/v1/packing/orders/" + pack1.id() + "/release", packA,
                new PackingDtos.QualityReleaseRequest("PASSED", "Lab OK"),
                PackingDtos.PackingOrderDto.class);

        // 2. Outsourced Packaging Job-Work: send 200 kg bulk + 400 pouches -> receive 390 packs + 2 kg bulk ret + 6 pouch ret + 4 damaged
        var pjw = post("/api/v1/packaging-jobwork/orders", packA,
                new PackagingJobWorkDtos.CreatePackagingJobWorkRequest(
                        today, today.plusDays(2), contractor.id(), whJw.id(),
                        skuBulk.id(), skuBesan500.id(), new BigDecimal("200.000"), new BigDecimal("3.00"), "Contractor batch"),
                PackagingJobWorkDtos.PackagingJobWorkOrderDto.class);
        var pjwIssued = post("/api/v1/packaging-jobwork/orders/" + pjw.id() + "/issue", packA,
                new PackagingJobWorkDtos.IssuePackagingJobWorkRequest(
                        today, whBulk.id(), new BigDecimal("200.000"),
                        skuPouch.id(), whPkg.id(), new BigDecimal("400.000")),
                PackagingJobWorkDtos.PackagingJobWorkOrderDto.class);
        assertThat(pjwIssued.bulkBalanceAtContractorKg()).isEqualByComparingTo("200.000");
        assertThat(pjwIssued.packagingBalanceAtContractorUnits()).isEqualByComparingTo("400.000");

        var pjwRec = post("/api/v1/packaging-jobwork/orders/" + pjw.id() + "/receive", packA,
                new PackagingJobWorkDtos.ReceivePackagingJobWorkRequest(
                        today, whFg.id(), whBulk.id(), whPkg.id(), skuPouch.id(),
                        390, new BigDecimal("2.000"), new BigDecimal("6.000"), new BigDecimal("4.000"),
                        true, null, today, today.plusDays(180), "PASSED", "Good packs"),
                PackagingJobWorkDtos.PackagingJobWorkOrderDto.class);
        assertThat(pjwRec.status()).isEqualTo("RECONCILED");
        assertThat(pjwRec.processLossKg()).isEqualByComparingTo("3.000");
        assertThat(pjwRec.bulkBalanceAtContractorKg()).isEqualByComparingTo("0.000");
        assertThat(pjwRec.packagingBalanceAtContractorUnits()).isEqualByComparingTo("0.000");
        assertThat(pjwRec.totalCharges()).isEqualByComparingTo("1170.00");

        // Verify combined FG dual-unit summary: 480 + 390 = 870 packs = 435.000 kg
        var fgFinalView = client.get()
                .uri("/api/v1/inventory/finished-goods")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + packA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<List<InventoryDtos.FinishedGoodsStockRow>>() {});
        var besanRowAfter = fgFinalView.getBody().stream()
                .filter(r -> r.skuCode().equals("BESAN-500G")).findFirst().orElseThrow();
        assertThat(besanRowAfter.releasedPacks()).isEqualTo(870L);
        assertThat(besanRowAfter.releasedQtyKg()).isEqualByComparingTo("435.000");

        // Verify batch traceability back to milling & opening dal lot!
        var trace = client.get()
                .uri("/api/v1/inventory/batches/" + pack1Rec.outputBatchId() + "/traceability")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + packA)
                .retrieve()
                .toEntity(BatchTraceabilityService.BatchTraceabilityDto.class);
        assertThat(trace.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(trace.getBody().lineage()).extracting(BatchTraceabilityService.TraceLinkDto::stage)
                .contains("PACKING_IN_HOUSE", "MILLING_IN_HOUSE");

        // Verify Trial Balance remains balanced Dr == Cr
        var tb = client.get()
                .uri("/api/v1/accounting/trial-balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<List<AccountingDtos.TrialBalanceRow>>() {});
        BigDecimal dr = tb.getBody().stream().map(AccountingDtos.TrialBalanceRow::totalDebit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cr = tb.getBody().stream().map(AccountingDtos.TrialBalanceRow::totalCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(dr).isEqualByComparingTo(cr);

        // Tenant B isolation check
        ResponseEntity<PageResponse<PackingDtos.PackingOrderDto>> bList = client.get()
                .uri("/api/v1/packing/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminB)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(bList.getBody().content()).isEmpty();

        ResponseEntity<String> bDirect = client.get()
                .uri("/api/v1/packing/orders/" + pack1.id())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminB)
                .retrieve()
                .toEntity(String.class);
        assertThat(bDirect.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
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
                .withFailMessage("POST %s failed with %s", uri, resp.getStatusCode())
                .isTrue();
        return resp.getBody();
    }
}
