package com.shreshth.erp;

import com.shreshth.erp.accounting.AccountingDtos;
import com.shreshth.erp.approvals.ApprovalStatus;
import com.shreshth.erp.auth.AuthDtos;
import com.shreshth.erp.auth.Role;
import com.shreshth.erp.auth.User;
import com.shreshth.erp.auth.UserRepository;
import com.shreshth.erp.common.PageResponse;
import com.shreshth.erp.inventory.InventoryDtos;
import com.shreshth.erp.inventory.InventoryService;
import com.shreshth.erp.inventory.StockTxType;
import com.shreshth.erp.masters.dto.MasterDtos;
import com.shreshth.erp.masters.entity.ProductCategory;
import com.shreshth.erp.masters.entity.WarehouseType;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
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
class ProcurementAndInventoryIntegrationTest {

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

        if (tenantRepository.findByCodeIgnoreCase("PROC_A").isEmpty()) {
            Tenant a = new Tenant();
            a.setCode("PROC_A");
            a.setName("Shreshth Test Mill A");
            a = tenantRepository.save(a);
            tenantAId = a.getId();

            Tenant b = new Tenant();
            b.setCode("PROC_B");
            b.setName("Mill B");
            b = tenantRepository.save(b);
            tenantBId = b.getId();

            String hash = passwordEncoder.encode("StrongPass@123");
            createUser(tenantAId, "admin_a", Role.ADMIN, hash);
            createUser(tenantAId, "purchase_a", Role.PURCHASE, hash);
            createUser(tenantAId, "accounts_a", Role.ACCOUNTS, hash);
            createUser(tenantAId, "store_a", Role.STOREKEEPER, hash);
            createUser(tenantBId, "admin_b", Role.ADMIN, hash);
        } else {
            tenantAId = tenantRepository.findByCodeIgnoreCase("PROC_A").orElseThrow().getId();
            tenantBId = tenantRepository.findByCodeIgnoreCase("PROC_B").orElseThrow().getId();
        }
    }

    private void createUser(UUID tenantId, String username, Role role, String hash) {
        User u = new User();
        u.setTenantId(tenantId);
        u.setUsername(username);
        u.setEmail(username + "@test.local");
        u.setFullName(username);
        u.setPasswordHash(hash);
        u.setRole(role);
        u.setActive(true);
        userRepository.save(u);
    }

    private String tokenFor(String tenantCode, String username) {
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
    void fullProcurementToFifoAndDoubleEntryAccountingAndTenantIsolation() {
        String adminA = tokenFor("PROC_A", "admin_a");
        String purchaseA = tokenFor("PROC_A", "purchase_a");
        String accountsA = tokenFor("PROC_A", "accounts_a");
        String storeA = tokenFor("PROC_A", "store_a");
        String adminB = tokenFor("PROC_B", "admin_b");

        // 1. Create masters for Tenant A
        var unit = post("/api/v1/masters/units", adminA,
                new MasterDtos.UnitRequest("KG", "Kilogram", new BigDecimal("1.000"), true),
                MasterDtos.UnitDto.class);
        var tax5 = post("/api/v1/masters/tax-rates", adminA,
                new MasterDtos.TaxRateRequest("GST5", "5% GST", "0713",
                        new BigDecimal("2.500"), new BigDecimal("2.500"), new BigDecimal("5.000"), true),
                MasterDtos.TaxRateDto.class);
        var whRaw = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-RAW", "Raw Godown", WarehouseType.RAW_GRAIN, "Bay 1", new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var whJw = post("/api/v1/masters/warehouses", adminA,
                new MasterDtos.WarehouseRequest("WH-JW", "Job Worker Virtual", WarehouseType.VIRTUAL_JOB_WORKER, "Outside", new BigDecimal("50000.000"), true),
                MasterDtos.WarehouseDto.class);
        var vendor = post("/api/v1/masters/farmers", purchaseA,
                new MasterDtos.FarmerRequest("VND-01", "Malwa Dal Suppliers", "9826000001", "Indore", "Indore", "MP", null, null, null, null, BigDecimal.ZERO, true),
                MasterDtos.FarmerDto.class);
        var prod = post("/api/v1/masters/products", adminA,
                new MasterDtos.ProductRequest("PROD-DAL", "Chana Dal", ProductCategory.RAW_DAL, "0713", tax5.id(), unit.id(), null, true, null, 365, null),
                MasterDtos.ProductDto.class);
        var sku = post("/api/v1/masters/skus", adminA,
                new MasterDtos.SkuRequest(prod.id(), unit.id(), "CHANA-DAL", "Chana Dal (kg)",
                        new BigDecimal("1.000"), new BigDecimal("80.00"), new BigDecimal("72.00"),
                        new BigDecimal("100.000"), null, true, 365, null),
                MasterDtos.SkuDto.class);

        LocalDate today = LocalDate.now();

        // 2. PO -> Approve -> GRN (1,000 kg @ 70.00 = 70,000) -> Post QC PASSED
        var po = post("/api/v1/procurement/orders", purchaseA,
                new ProcurementDtos.PoRequest(today, today.plusDays(2), vendor.id(), whRaw.id(), null, "Dal PO",
                        List.of(new ProcurementDtos.PoLineRequest(sku.id(), new BigDecimal("1000.000"), new BigDecimal("70.00"), tax5.id()))),
                ProcurementDtos.PoDto.class);
        var approvedPo = post("/api/v1/procurement/orders/" + po.id() + "/approve", adminA, null, ProcurementDtos.PoDto.class);
        assertThat(approvedPo.status()).isEqualTo("APPROVED");

        var grn = post("/api/v1/procurement/grns", storeA,
                new ProcurementDtos.GrnRequest(today, vendor.id(), po.id(), whRaw.id(), null,
                        "MP09AA1234", "WB-01", "Weighbridge verified",
                        List.of(new ProcurementDtos.GrnLineRequest(
                                approvedPo.lines().getFirst().id(), sku.id(), 20,
                                new BigDecimal("1020.000"), new BigDecimal("20.000"),
                                null, BigDecimal.ZERO, new BigDecimal("70.00"),
                                new BigDecimal("10.000"), new BigDecimal("0.500"),
                                "BATCH-DAL-01", today.plusDays(180)))),
                ProcurementDtos.GrnDto.class);

        var postedGrn = post("/api/v1/procurement/grns/" + grn.id() + "/post", storeA,
                new ProcurementDtos.GrnPostQcRequest("PASSED", "Good quality"), ProcurementDtos.GrnDto.class);
        assertThat(postedGrn.status()).isEqualTo("POSTED");
        assertThat(postedGrn.lines().getFirst().receivedQty()).isEqualByComparingTo("1000.000");

        // 3. Post Purchase Invoice (70,000 + 5% GST 3,500 = 73,500) -> verify balanced Journal Entry!
        var invoice = post("/api/v1/procurement/invoices", accountsA,
                new ProcurementDtos.PurchaseInvoiceRequest("INV-VND-01", today, today.plusDays(15), vendor.id(),
                        po.id(), postedGrn.id(), false, BigDecimal.ZERO, BigDecimal.ZERO,
                        List.of(new ProcurementDtos.PurchaseInvoiceLineRequest(
                                postedGrn.lines().getFirst().id(), sku.id(),
                                new BigDecimal("1000.000"), new BigDecimal("70.00"), tax5.id()))),
                ProcurementDtos.PurchaseInvoiceDto.class);
        assertThat(invoice.taxableAmount()).isEqualByComparingTo("70000.00");
        assertThat(invoice.cgstAmount()).isEqualByComparingTo("1750.00");
        assertThat(invoice.sgstAmount()).isEqualByComparingTo("1750.00");
        assertThat(invoice.totalAmount()).isEqualByComparingTo("73500.00");
        assertThat(invoice.journalEntryId()).isNotNull();

        // Check Trial Balance balances (Total Debits == Total Credits)
        var tbResp = client.get()
                .uri("/api/v1/accounting/trial-balance")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountsA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<List<AccountingDtos.TrialBalanceRow>>() {});
        assertThat(tbResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        BigDecimal tbDebit = tbResp.getBody().stream().map(AccountingDtos.TrialBalanceRow::totalDebit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tbCredit = tbResp.getBody().stream().map(AccountingDtos.TrialBalanceRow::totalCredit).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(tbDebit).isEqualByComparingTo("73500.00");
        assertThat(tbCredit).isEqualByComparingTo("73500.00");

        // 4. Transfer 500 kg to Virtual Job-Worker warehouse (never a sale)
        var batchesResp = client.get()
                .uri("/api/v1/inventory/batches?skuId=" + sku.id())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + storeA)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<PageResponse<InventoryDtos.StockBatchDto>>() {});
        UUID batchId = batchesResp.getBody().content().getFirst().id();

        var transfer = post("/api/v1/inventory/transfers", storeA,
                new InventoryDtos.StockTransferRequest(today, batchId, whJw.id(), null, new BigDecimal("500.000"), "Sent for job work"),
                InventoryDtos.StockTransferDto.class);
        assertThat(transfer.quantity()).isEqualByComparingTo("500.000");

        // 5. Partial Vendor Payment (33,500) allocated to invoice -> outstanding should be 40,000
        var payment = post("/api/v1/procurement/payments", accountsA,
                new ProcurementDtos.VendorPaymentRequest(today, vendor.id(), "BANK", null, "NEFT-01",
                        new BigDecimal("33500.00"), "Part payment",
                        List.of(new ProcurementDtos.PaymentAllocationRequest(invoice.id(), new BigDecimal("33500.00")))),
                ProcurementDtos.VendorPaymentDto.class);
        assertThat(payment.unallocatedAmount()).isEqualByComparingTo("0.00");

        var ledgerResp = client.get()
                .uri("/api/v1/procurement/vendors/" + vendor.id() + "/ledger")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accountsA)
                .retrieve()
                .toEntity(ProcurementDtos.VendorLedgerResponse.class);
        assertThat(ledgerResp.getBody().currentPayable()).isEqualByComparingTo("40000.00");

        // 6. Stock adjustment request + ADMIN approval
        var adj = post("/api/v1/inventory/adjustments", storeA,
                new InventoryDtos.StockAdjustmentRequest(today, batchId, new BigDecimal("-10.000"), "Moisture shrinkage"),
                InventoryDtos.StockAdjustmentDto.class);
        assertThat(adj.status()).isEqualTo(ApprovalStatus.PENDING);

        var approvedAdj = post("/api/v1/inventory/adjustments/" + adj.id() + "/approve", adminA,
                new com.shreshth.erp.approvals.ApprovalService.DecisionRequest("Approved shrinkage"),
                InventoryDtos.StockAdjustmentDto.class);
        assertThat(approvedAdj.status()).isEqualTo(ApprovalStatus.APPROVED);

        // 7. Tenant B isolation check on Procurement & Inventory & Accounting
        ResponseEntity<PageResponse<ProcurementDtos.PoDto>> poListB = client.get()
                .uri("/api/v1/procurement/orders")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminB)
                .retrieve()
                .toEntity(new ParameterizedTypeReference<>() {});
        assertThat(poListB.getBody().content()).isEmpty();

        ResponseEntity<String> directGrnB = client.get()
                .uri("/api/v1/procurement/grns/" + postedGrn.id())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminB)
                .retrieve()
                .toEntity(String.class);
        assertThat(directGrnB.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        // 8. FIFO consumption proof: add second batch @ 75.00, consume 550 kg -> takes 490 from batch 1 + 60 from batch 2
        TenantContext.setTenantId(tenantAId);
        try {
            inventoryService.receiveBatchByIds(
                    "BATCH-DAL-02", sku.id(), whRaw.id(), null, "OpeningStock", null,
                    today.plusDays(1), null, null,
                    new BigDecimal("200.000"), 0, new BigDecimal("75.00"), null,
                    com.shreshth.erp.inventory.QualityStatus.RELEASED, StockTxType.OPENING, "Second lot");

            var slices = inventoryService.consumeFifo(
                    sku.id(), whRaw.id(), new BigDecimal("550.000"), today.plusDays(1),
                    StockTxType.PRODUCTION_ISSUE, "TestConsume", null, "FIFO verification", false);

            assertThat(slices).hasSize(2);
            assertThat(slices.get(0).batch().getBatchNumber()).isEqualTo("BATCH-DAL-01");
            assertThat(slices.get(0).quantityConsumed()).isEqualByComparingTo("490.000");
            assertThat(slices.get(1).batch().getBatchNumber()).isEqualTo("BATCH-DAL-02");
            assertThat(slices.get(1).quantityConsumed()).isEqualByComparingTo("60.000");
        } finally {
            TenantContext.clear();
        }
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
                .as("POST %s failed with %s", uri, resp.getStatusCode())
                .isTrue();
        return resp.getBody();
    }
}
