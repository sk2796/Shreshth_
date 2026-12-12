package com.shreshth.erp.common;

import com.shreshth.erp.accounting.AccountingSeedService;
import com.shreshth.erp.auth.Role;
import com.shreshth.erp.auth.User;
import com.shreshth.erp.auth.UserRepository;
import com.shreshth.erp.boms.BomDtos;
import com.shreshth.erp.boms.BomService;
import com.shreshth.erp.boms.BomType;
import com.shreshth.erp.masters.entity.*;
import com.shreshth.erp.masters.repository.*;
import com.shreshth.erp.procurement.dto.ProcurementDtos;
import com.shreshth.erp.procurement.service.GoodsReceiptService;
import com.shreshth.erp.procurement.service.ProcurementOrderService;
import com.shreshth.erp.procurement.service.PurchaseInvoiceService;
import com.shreshth.erp.procurement.service.VendorPaymentService;
import com.shreshth.erp.tenant.Tenant;
import com.shreshth.erp.tenant.TenantContext;
import com.shreshth.erp.tenant.TenantRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final UnitRepository unitRepository;
    private final TaxRateRepository taxRateRepository;
    private final WarehouseRepository warehouseRepository;
    private final StorageLocationRepository locationRepository;
    private final FarmerRepository farmerRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final SkuRepository skuRepository;
    private final PriceListRepository priceListRepository;
    private final AccountingSeedService accountingSeedService;
    private final BomService bomService;
    private final ProcurementOrderService poService;
    private final GoodsReceiptService grnService;
    private final PurchaseInvoiceService invoiceService;
    private final VendorPaymentService paymentService;
    private final com.shreshth.erp.production.ProductionService productionService;
    private final com.shreshth.erp.jobwork.JobWorkService jobWorkService;
    private final com.shreshth.erp.packing.PackingService packingService;
    private final com.shreshth.erp.packagingjobwork.PackagingJobWorkService packagingJobWorkService;
    private final com.shreshth.erp.sales.service.SalesOrderService salesOrderService;
    private final com.shreshth.erp.sales.service.DeliveryChallanService challanService;
    private final com.shreshth.erp.sales.service.SalesInvoiceService salesInvoiceService;
    private final com.shreshth.erp.sales.service.ReceivablesService receivablesService;
    private final com.shreshth.erp.crm.CrmService crmService;
    private final PasswordEncoder passwordEncoder;
    private final TransactionTemplate txTemplate;

    public DemoDataSeeder(
            TenantRepository tenantRepository,
            UserRepository userRepository,
            UnitRepository unitRepository,
            TaxRateRepository taxRateRepository,
            WarehouseRepository warehouseRepository,
            StorageLocationRepository locationRepository,
            FarmerRepository farmerRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            SkuRepository skuRepository,
            PriceListRepository priceListRepository,
            AccountingSeedService accountingSeedService,
            BomService bomService,
            ProcurementOrderService poService,
            GoodsReceiptService grnService,
            PurchaseInvoiceService invoiceService,
            VendorPaymentService paymentService,
            com.shreshth.erp.production.ProductionService productionService,
            com.shreshth.erp.jobwork.JobWorkService jobWorkService,
            com.shreshth.erp.packing.PackingService packingService,
            com.shreshth.erp.packagingjobwork.PackagingJobWorkService packagingJobWorkService,
            com.shreshth.erp.sales.service.SalesOrderService salesOrderService,
            com.shreshth.erp.sales.service.DeliveryChallanService challanService,
            com.shreshth.erp.sales.service.SalesInvoiceService salesInvoiceService,
            com.shreshth.erp.sales.service.ReceivablesService receivablesService,
            com.shreshth.erp.crm.CrmService crmService,
            PasswordEncoder passwordEncoder,
            PlatformTransactionManager transactionManager
    ) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.unitRepository = unitRepository;
        this.taxRateRepository = taxRateRepository;
        this.warehouseRepository = warehouseRepository;
        this.locationRepository = locationRepository;
        this.farmerRepository = farmerRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.skuRepository = skuRepository;
        this.priceListRepository = priceListRepository;
        this.accountingSeedService = accountingSeedService;
        this.bomService = bomService;
        this.poService = poService;
        this.grnService = grnService;
        this.invoiceService = invoiceService;
        this.paymentService = paymentService;
        this.productionService = productionService;
        this.jobWorkService = jobWorkService;
        this.packingService = packingService;
        this.packagingJobWorkService = packagingJobWorkService;
        this.salesOrderService = salesOrderService;
        this.challanService = challanService;
        this.salesInvoiceService = salesInvoiceService;
        this.receivablesService = receivablesService;
        this.crmService = crmService;
        this.passwordEncoder = passwordEncoder;
        this.txTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (tenantRepository.existsByCodeIgnoreCase("SHRESHTH")) {
            return;
        }
        log.info("Seeding realistic Shreshth Agro ERP demo data...");
        txTemplate.executeWithoutResult(_ -> {
            Tenant shreshth = createTenant(
                    "SHRESHTH",
                    "Shreshth Agro Mills Pvt. Ltd.",
                    "23AABCS1429B1Z5",
                    "23",
                    "Plot 14, Industrial Area, Sehore, Madhya Pradesh",
                    "+91-98260-11001",
                    "ops@shreshthagro.in",
                    new BigDecimal("96.000"),
                    new BigDecimal("98.000")
            );
            seedPrimaryTenantData(shreshth);
        });

        txTemplate.executeWithoutResult(_ -> {
            Tenant aarav = createTenant(
                    "AARAV",
                    "Aarav Roller Flour Mills",
                    "09AAACA1111B1Z2",
                    "09",
                    "NH-24 Mill Road, Hapur, Uttar Pradesh",
                    "+91-98110-22002",
                    "admin@aaravmills.in",
                    new BigDecimal("95.500"),
                    new BigDecimal("97.500")
            );
            seedSecondaryTenantUsers(aarav);
        });
        log.info("Demo data seeding complete.");
    }

    private Tenant createTenant(
            String code, String name, String gstin, String stateCode,
            String address, String phone, String email,
            BigDecimal yieldMin, BigDecimal yieldMax
    ) {
        Tenant t = new Tenant();
        t.setCode(code);
        t.setName(name);
        t.setGstin(gstin);
        t.setStateCode(stateCode);
        t.setAddress(address);
        t.setPhone(phone);
        t.setEmail(email);
        t.setExpectedYieldMin(yieldMin);
        t.setExpectedYieldMax(yieldMax);
        t.setActive(true);
        return tenantRepository.save(t);
    }

    private void seedPrimaryTenantData(Tenant tenant) {
        TenantContext.setTenantId(tenant.getId());
        try {
            accountingSeedService.ensureDefaultAccounts(tenant.getId());
            String encodedPass = passwordEncoder.encode("Password@123");
            for (Role role : Role.values()) {
                User u = new User();
                u.setTenantId(tenant.getId());
                u.setUsername(role.name().toLowerCase());
                u.setEmail(role.name().toLowerCase() + "@shreshthagro.in");
                u.setFullName("Shreshth " + role.name() + " User");
                u.setPasswordHash(encodedPass);
                u.setRole(role);
                u.setActive(true);
                userRepository.save(u);
            }

            Unit kg = saveUnit("KG", "Kilogram", "1.000");
            Unit pcs = saveUnit("PCS", "Piece / Pouch", "1.000");
            Unit g100 = saveUnit("G100", "100 g Pouch", "0.100");
            Unit g500 = saveUnit("G500", "500 g Pouch", "0.500");
            Unit pack1 = saveUnit("PACK1", "1 kg Pack", "1.000");
            Unit pack5 = saveUnit("PACK5", "5 kg Retail Pack", "5.000");
            Unit pack10 = saveUnit("PACK10", "10 kg Retail Pack", "10.000");
            saveUnit("BAG50", "50 kg Bag", "50.000");
            saveUnit("QTL", "Quintal (100 kg)", "100.000");

            TaxRate gst0Grain = saveTaxRate("GST0-GRAIN", "Exempt Raw Grain & Dal", "1001", "0.000", "0.000", "0.000");
            TaxRate gst5Flour = saveTaxRate("GST5-FLOUR", "GST 5% Branded Flour & Besan", "1101", "2.500", "2.500", "5.000");
            TaxRate gst18Pkg = saveTaxRate("GST18-PKG", "GST 18% Packaging Material", "3923", "9.000", "9.000", "18.000");
            TaxRate gst0Bran = saveTaxRate("GST0-BRAN", "Exempt Wheat Bran", "2302", "0.000", "0.000", "0.000");

            Warehouse whRaw = saveWarehouse("WH-RAW-01", "Raw Material Silo & Godown", WarehouseType.RAW_GRAIN, "Bay A, Sehore Plant", "500000.000");
            Warehouse whPkg = saveWarehouse("WH-PKG-01", "Packaging Consumables Store", WarehouseType.PACKAGING_STORE, "Bay B, Mezzanine", "80000.000");
            Warehouse whBulk = saveWarehouse("WH-BULK-01", "Bulk Finished Hopper", WarehouseType.BULK_FLOUR, "Mill Floor 1", "60000.000");
            Warehouse whFg = saveWarehouse("WH-FG-01", "Finished Goods Dispatch Store", WarehouseType.FINISHED_GOODS, "Bay C, Dock 1-4", "250000.000");
            Warehouse whBran = saveWarehouse("WH-BRAN-01", "Bran & By-Product Shed", WarehouseType.BYPRODUCT, "Bay D", "60000.000");
            Warehouse whJw = saveWarehouse("WH-JW-01", "Virtual Job-Worker Location", WarehouseType.VIRTUAL_JOB_WORKER, "Outsourced Contractors", "100000.000");

            StorageLocation locRawBay1 = saveLocation(whRaw, "RACK-A1", "Wheat & Dal Bay 1", "BAY");
            StorageLocation locPkgR1 = saveLocation(whPkg, "PKG-R1", "Pouches & Rolls Rack", "RACK");

            Farmer farmer1 = saveVendor("FRM-001", "Rameshwar Patidar", VendorType.FARMER, null, "9826112345", "Ashta", "Sehore", "Madhya Pradesh", "24500.00", 7, "Wheat");
            Farmer dalVendor = saveVendor("VND-DAL-01", "Malwa Pulses & Agro Traders", VendorType.GRAIN_TRADER, "23AABCM1234K1Z8", "9826554321", "Indore", "Indore", "Madhya Pradesh", "0.00", 15, "Chana Dal, Wheat");
            Farmer pkgVendor = saveVendor("VND-PKG-01", "Narmada FlexiPack Industries", VendorType.PACKAGING_VENDOR, "23AAACN9988L1Z3", "9826998877", "Govindpura", "Bhopal", "Madhya Pradesh", "0.00", 30, "Pouches, Rolls, Cartons");
            Farmer jwVendor = saveVendor("JW-MILL-01", "Mahakal Job-Work Processors", VendorType.JOB_WORKER, "23AABJM4455M1Z1", "9826776655", "Ujjain", "Ujjain", "Madhya Pradesh", "0.00", 15, "Outsourced Grinding & Packing");

            Customer cust1 = saveCustomer("CUST-001", "Bhopal Kirana Wholesale", "Bhopal Kirana", CustomerCategory.WHOLESALE, "Bhopal", "23AABCB1234D1Z9", "23", "9425011223", "500000.00", 15);
            saveCustomer("CUST-002", "Indore SuperMart Distributors", "Indore SuperMart", CustomerCategory.DISTRIBUTOR, "Indore", "23AAACI9876E1Z4", "23", "9425144556", "1000000.00", 30);
            saveCustomer("CUST-003", "Sehore Retail Mart", "Sehore Mart", CustomerCategory.RETAIL, "Sehore", "23AAACS5555F1Z1", "23", "9823077889", "100000.00", 7);

            Product rawWheat = saveProduct("PROD-WHEAT", "MP Sharbati Wheat (Raw)", ProductCategory.RAW_WHEAT, ItemType.RAW_MATERIAL, "1001", gst0Grain, kg, 365);
            Product rawDal = saveProduct("PROD-DAL", "Chana Dal (Raw)", ProductCategory.RAW_DAL, ItemType.RAW_MATERIAL, "0713", gst0Grain, kg, 365);
            Product pkgMat = saveProduct("PROD-PKG", "Printed Packaging Pouches & Cartons", ProductCategory.PACKAGING_MATERIAL, ItemType.PACKAGING_MATERIAL, "3923", gst18Pkg, pcs, null);
            Product bulkAtta = saveProduct("PROD-BULK-ATTA", "Chakki Fresh Bulk Atta", ProductCategory.BULK_FLOUR, ItemType.SEMI_FINISHED, "1101", gst5Flour, kg, 90);
            Product retailAtta = saveProduct("PROD-ATTA", "Shreshth Chakki Fresh Atta", ProductCategory.RETAIL_PACK, ItemType.FINISHED_GOOD, "1101", gst5Flour, kg, 120);
            Product bulkBesan = saveProduct("PROD-BULK-BESAN", "Fine Besan (Bulk)", ProductCategory.BULK_FLOUR, ItemType.SEMI_FINISHED, "1106", gst5Flour, kg, 120);
            Product retailBesan = saveProduct("PROD-BESAN", "Shreshth Pure Besan", ProductCategory.RETAIL_PACK, ItemType.FINISHED_GOOD, "1106", gst5Flour, kg, 180);
            Product retailSattu = saveProduct("PROD-SATTU", "Shreshth Roasted Chana Sattu", ProductCategory.RETAIL_PACK, ItemType.FINISHED_GOOD, "1106", gst5Flour, kg, 180);
            Product retailSooji = saveProduct("PROD-SOOJI", "Shreshth Bombay Sooji", ProductCategory.RETAIL_PACK, ItemType.FINISHED_GOOD, "1103", gst5Flour, kg, 120);
            Product retailMaida = saveProduct("PROD-MAIDA", "Shreshth Fine Maida", ProductCategory.RETAIL_PACK, ItemType.FINISHED_GOOD, "1101", gst5Flour, kg, 120);
            Product masala = saveProduct("PROD-MASALA", "Shreshth Turmeric Powder", ProductCategory.RAW_SPICE, ItemType.FINISHED_GOOD, "0910", gst5Flour, kg, 365);
            Product bran = saveProduct("PROD-BRAN", "Wheat Bran (Choker)", ProductCategory.BYPRODUCT_BRAN, ItemType.BYPRODUCT, "2302", gst0Bran, kg, 60);

            Sku wheatSku = saveSku(rawWheat, kg, "WHEAT-RAW-KG", "Sharbati Raw Wheat (kg)", "1.000", "32.00", "29.50", "5000.000");
            Sku dalSku = saveSku(rawDal, kg, "CHANA-DAL-KG", "Chana Dal Raw (kg)", "1.000", "75.00", "70.00", "2000.000");
            Sku pouch500 = saveSku(pkgMat, pcs, "POUCH-500G", "500 g Printed Laminate Pouch", "1.000", "2.50", "2.00", "5000.000");
            saveSku(pkgMat, pcs, "BOPP-BAG-10KG", "10 kg BOPP Woven Bag", "1.000", "14.00", "12.00", "1000.000");
            saveSku(bulkAtta, kg, "ATTA-BULK-KG", "Chakki Fresh Bulk Flour (kg)", "1.000", "40.00", "35.00", "1000.000");
            Sku atta5 = saveSku(retailAtta, pack5, "ATTA-5KG", "Shreshth Chakki Atta 5 kg Pack", "5.000", "225.00", "195.00", "200.000");
            Sku atta10 = saveSku(retailAtta, pack10, "ATTA-10KG", "Shreshth Chakki Atta 10 kg Pack", "10.000", "440.00", "380.00", "150.000");
            Sku besanBulk = saveSku(bulkBesan, kg, "BESAN-BULK-KG", "Pure Besan Bulk (kg)", "1.000", "88.00", "82.00", "500.000");
            Sku besan500 = saveSku(retailBesan, g500, "BESAN-500G", "Shreshth Besan 500 g Pack", "0.500", "52.00", "46.00", "300.000");
            saveSku(retailBesan, pack1, "BESAN-1KG", "Shreshth Besan 1 kg Pack", "1.000", "102.00", "90.00", "200.000");
            saveSku(retailSattu, g500, "SATTU-500G", "Shreshth Sattu 500 g Pack", "0.500", "65.00", "58.00", "200.000");
            saveSku(retailSooji, g500, "SOOJI-500G", "Shreshth Sooji 500 g Pack", "0.500", "30.00", "26.00", "200.000");
            saveSku(retailMaida, pack1, "MAIDA-1KG", "Shreshth Maida 1 kg Pack", "1.000", "45.00", "40.00", "200.000");
            saveSku(masala, g100, "HALDI-100G", "Shreshth Turmeric Powder 100 g", "0.100", "35.00", "30.00", "500.000");
            Sku branKg = saveSku(bran, kg, "BRAN-KG", "Wheat Bran Loose (kg)", "1.000", "26.00", "22.00", "500.000");

            PriceList pl = new PriceList();
            pl.setTenantId(tenant.getId());
            pl.setCode("PL-WHOLESALE-2026");
            pl.setName("Standard Wholesale Rate Card 2026");
            pl.setEffectiveFrom(LocalDate.of(2026, 1, 1));
            pl.setDefault(true);
            pl.setActive(true);
            pl.getItems().add(priceItem(tenant, pl, atta5, "192.00", "10.000"));
            pl.getItems().add(priceItem(tenant, pl, atta10, "375.00", "5.000"));
            pl.getItems().add(priceItem(tenant, pl, besan500, "44.00", "20.000"));
            pl.getItems().add(priceItem(tenant, pl, branKg, "21.50", "50.000"));
            priceListRepository.save(pl);

            // Seed sample BOMs
            bomService.create(new BomDtos.BomRequest(
                    "BOM-BESAN-01", "Chana Dal to Bulk Besan", BomType.PRODUCTION,
                    besanBulk.getId(), new BigDecimal("980.000"), new BigDecimal("98.000"), 1, true,
                    List.of(new BomDtos.BomComponentRequest(dalSku.getId(), new BigDecimal("1000.000"), false, "Cleaned Chana Dal"))
            ));
            bomService.create(new BomDtos.BomRequest(
                    "BOM-PKG-BESAN-500G", "Pack Bulk Besan into 500g Pouches", BomType.PACKAGING,
                    besan500.getId(), new BigDecimal("500.000"), new BigDecimal("99.500"), 1, true,
                    List.of(
                            new BomDtos.BomComponentRequest(besanBulk.getId(), new BigDecimal("500.000"), false, "Bulk Besan"),
                            new BomDtos.BomComponentRequest(pouch500.getId(), new BigDecimal("1000.000"), true, "500g printed pouches")
                    )
            ));

            // Seed sample PO -> GRN -> Stock Batch -> Purchase Invoice -> Partial Vendor Payment
            LocalDate today = LocalDate.now();
            var po = poService.createOrder(new ProcurementDtos.PoRequest(
                    today.minusDays(3), today.minusDays(1), dalVendor.getId(), whRaw.getId(), null,
                    "Chana Dal lot for Besan",
                    List.of(new ProcurementDtos.PoLineRequest(dalSku.getId(), new BigDecimal("1000.000"), new BigDecimal("70.00"), gst5Flour.getId()))
            ));
            poService.approveOrder(po.id());

            var grn = grnService.create(new ProcurementDtos.GrnRequest(
                    today.minusDays(2), dalVendor.getId(), po.id(), whRaw.getId(), locRawBay1.getId(),
                    "MP-09-TR-4411", "WB-1042", "Initial Chana Dal receipt",
                    List.of(new ProcurementDtos.GrnLineRequest(
                            po.lines().getFirst().id(), dalSku.getId(), 20, null, null,
                            new BigDecimal("1000.000"), BigDecimal.ZERO, new BigDecimal("70.00"),
                            new BigDecimal("10.500"), new BigDecimal("0.400"), "LOT-DAL-2026-01", today.plusDays(300)))
            ));
            var postedGrn = grnService.postAndInspect(grn.id(), new ProcurementDtos.GrnPostQcRequest("PASSED", "Moisture and quality OK"));

            var wheatGrn = grnService.create(new ProcurementDtos.GrnRequest(
                    today.minusDays(1), farmer1.getId(), null, whRaw.getId(), locRawBay1.getId(),
                    "MP-37-AA-9001", "WB-1048", "Sharbati wheat 50kg bags",
                    List.of(new ProcurementDtos.GrnLineRequest(
                            null, wheatSku.getId(), 40, new BigDecimal("2040.000"), new BigDecimal("40.000"),
                            null, BigDecimal.ZERO, new BigDecimal("28.50"),
                            new BigDecimal("11.200"), new BigDecimal("0.300"), "LOT-WHT-2026-01", today.plusDays(330)))
            ));
            grnService.postAndInspect(wheatGrn.id(), new ProcurementDtos.GrnPostQcRequest("PASSED", "Clean Sharbati wheat"));

            var inv = invoiceService.createAndPostInvoice(new ProcurementDtos.PurchaseInvoiceRequest(
                    "MP-INV-881", today.minusDays(2), today.plusDays(13), dalVendor.getId(),
                    po.id(), postedGrn.id(), false, BigDecimal.ZERO, BigDecimal.ZERO,
                    List.of(new ProcurementDtos.PurchaseInvoiceLineRequest(
                            postedGrn.lines().getFirst().id(), dalSku.getId(), new BigDecimal("1000.000"),
                            new BigDecimal("70.00"), gst5Flour.getId()))
            ));

            paymentService.recordPayment(new ProcurementDtos.VendorPaymentRequest(
                    today.minusDays(1), dalVendor.getId(), "BANK", null, "UTR-99201122",
                    new BigDecimal("35000.00"), "Advance part-payment",
                    List.of(new ProcurementDtos.PaymentAllocationRequest(inv.id(), new BigDecimal("35000.00")))
            ));

            // Blueprint Launch Scenario: 500 kg Chana Dal outsourced + 500 kg in-house Besan
            var jwOrder = jobWorkService.create(new com.shreshth.erp.jobwork.JobWorkDtos.CreateJobWorkOrderRequest(
                    today.minusDays(1), today.plusDays(2), jwVendor.getId(), whJw.getId(),
                    dalSku.getId(), besanBulk.getId(), branKg.getId(),
                    new BigDecimal("500.000"), new BigDecimal("4.50"), "Outsourced Besan grinding batch 1"
            ));
            jobWorkService.issueMaterial(jwOrder.id(), new com.shreshth.erp.jobwork.JobWorkDtos.IssueToJobWorkerRequest(
                    today.minusDays(1), whRaw.getId(), new BigDecimal("500.000")
            ));
            jobWorkService.receiveProcessed(jwOrder.id(), new com.shreshth.erp.jobwork.JobWorkDtos.ReceiveFromJobWorkerRequest(
                    today, whBulk.getId(), whBran.getId(),
                    new BigDecimal("485.000"), new BigDecimal("5.000"), BigDecimal.ZERO,
                    null, true, null, "PASSED", today.plusDays(120), "Reconciled outsourced Besan"
            ));

            var prodOrder = productionService.createOrder(new com.shreshth.erp.production.ProductionDtos.CreateProductionOrderRequest(
                    "MILL-BESAN-001", today, null, dalSku.getId(), besanBulk.getId(), branKg.getId(),
                    whRaw.getId(), whBulk.getId(), whBran.getId(), "Pulverizer-Line-1", "Rajesh Verma",
                    new BigDecimal("500.000"), "In-house Besan milling from remaining 500 kg"
            ));
            productionService.issueMaterials(prodOrder.id(), new com.shreshth.erp.production.ProductionDtos.IssueMaterialRequest(
                    today, new BigDecimal("500.000"), "FIFO Chana Dal issue"
            ));
            productionService.closeBatch(prodOrder.id(), new com.shreshth.erp.production.ProductionDtos.CloseBatchRequest(
                    new BigDecimal("488.000"), new BigDecimal("4.000"),
                    new BigDecimal("1200.00"), new BigDecimal("800.00"), today.plusDays(120), "97.6% yield achieved"
            ));

            // Phase 4 Seed: Packaging pouches GRN + In-house Besan 500g packing + Outsourced packaging job-work
            var pkgGrn = grnService.create(new ProcurementDtos.GrnRequest(
                    today.minusDays(2), pkgVendor.getId(), null, whPkg.getId(), locPkgR1.getId(),
                    "MP-04-PK-1122", "WB-1040", "Printed 500g Besan pouches",
                    List.of(new ProcurementDtos.GrnLineRequest(
                            null, pouch500.getId(), 2, null, null,
                            new BigDecimal("2000.000"), BigDecimal.ZERO, new BigDecimal("2.00"),
                            BigDecimal.ZERO, BigDecimal.ZERO, "PKG-POUCH-500G-01", null))
            ));
            grnService.postAndInspect(pkgGrn.id(), new ProcurementDtos.GrnPostQcRequest("PASSED", "Print & gauge verified"));

            var packOrder = packingService.create(new com.shreshth.erp.packing.PackingDtos.CreatePackingOrderRequest(
                    today, prodOrder.id(), null, null,
                    besanBulk.getId(), whBulk.getId(), besan500.getId(), whFg.getId(),
                    "FFS-Pouch-Line-1", new BigDecimal("250.000"), new BigDecimal("52.00"), "In-house Besan 500g packing"
            ));
            var packIssued = packingService.issueMaterials(packOrder.id(), new com.shreshth.erp.packing.PackingDtos.IssueToPackingRequest(
                    today, new BigDecimal("250.000"), null,
                    List.of(new com.shreshth.erp.packing.PackingDtos.PackagingConsumableIssueRequest(
                            pouch500.getId(), whPkg.getId(), new BigDecimal("500.000")))
            ));
            packingService.reconcile(packIssued.id(), new com.shreshth.erp.packing.PackingDtos.ReconcilePackingRequest(
                    today, 496, BigDecimal.ZERO, new BigDecimal("350.00"),
                    today, today.plusDays(180), "PASSED",
                    List.of(new com.shreshth.erp.packing.PackingDtos.PackagingConsumableReconcileRequest(
                            packIssued.materialIssues().getFirst().id(),
                            new BigDecimal("496.000"), new BigDecimal("2.000"), new BigDecimal("2.000"))),
                    null
            ));

            var pkgJw = packagingJobWorkService.create(new com.shreshth.erp.packagingjobwork.PackagingJobWorkDtos.CreatePackagingJobWorkRequest(
                    today, today.plusDays(2), jwVendor.getId(), whJw.getId(),
                    besanBulk.getId(), besan500.getId(), new BigDecimal("200.000"), new BigDecimal("3.00"),
                    "Outsourced Besan 500g pouch packing"
            ));
            packagingJobWorkService.issueMaterials(pkgJw.id(), new com.shreshth.erp.packagingjobwork.PackagingJobWorkDtos.IssuePackagingJobWorkRequest(
                    today, whBulk.getId(), new BigDecimal("200.000"),
                    pouch500.getId(), whPkg.getId(), new BigDecimal("400.000")
            ));
            packagingJobWorkService.receiveAndReconcile(pkgJw.id(), new com.shreshth.erp.packagingjobwork.PackagingJobWorkDtos.ReceivePackagingJobWorkRequest(
                    today, whFg.getId(), whBulk.getId(), whPkg.getId(), pouch500.getId(),
                    390, new BigDecimal("2.000"), new BigDecimal("6.000"), new BigDecimal("4.000"),
                    true, null, today, today.plusDays(180), "PASSED", "Outsourced packing batch reconciled"
            ));

            // Phase 5 Seed: Quotation -> Sales Order -> FEFO Dispatch -> GST Invoice -> Partial Collection
            var quote = salesOrderService.createQuotation(new com.shreshth.erp.sales.dto.SalesDtos.CreateQuotationRequest(
                    today.minusDays(1), today.plusDays(14), cust1.getId(), pl.getId(),
                    "Monthly Besan wholesale quote",
                    List.of(new com.shreshth.erp.sales.dto.SalesDtos.SalesLineRequest(
                            besan500.getId(), 120, null, BigDecimal.ZERO, gst5Flour.getId()))
            ));
            var so = salesOrderService.createOrder(new com.shreshth.erp.sales.dto.SalesDtos.CreateSalesOrderRequest(
                    today, today.plusDays(1), cust1.getId(), quote.id(), pl.getId(), whFg.getId(),
                    "Confirmed Besan dispatch",
                    List.of(new com.shreshth.erp.sales.dto.SalesDtos.SalesLineRequest(
                            besan500.getId(), 100, null, BigDecimal.ZERO, gst5Flour.getId()))
            ));
            var dc = challanService.dispatch(new com.shreshth.erp.sales.dto.SalesDtos.CreateDeliveryChallanRequest(
                    today, cust1.getId(), so.id(), whFg.getId(),
                    "MP-04-GC-8821", "Malwa Logistics", "LR-9921", null, "FEFO dispatch",
                    List.of(new com.shreshth.erp.sales.dto.SalesDtos.DispatchLineRequest(
                            so.lines().getFirst().id(), besan500.getId(), 100))
            ));
            salesInvoiceService.createAndPost(new com.shreshth.erp.sales.dto.SalesDtos.CreateSalesInvoiceRequest(
                    today, today.plusDays(15), cust1.getId(), so.id(), dc.id(),
                    "GST Tax Invoice for Besan 500g", null
            ));
            receivablesService.recordReceipt(new com.shreshth.erp.sales.dto.SalesDtos.CustomerReceiptRequest(
                    today, cust1.getId(), "BANK", null, "UPI-44881122",
                    new BigDecimal("2500.00"), true, "Advance UPI collection", null
            ));

            // Phase 7 Seed: CRM Leads, Interactions & Follow-Ups
            var lead1 = crmService.createLead(new com.shreshth.erp.crm.CrmDtos.CreateLeadRequest(
                    "Dewas Annapurna SuperBazaar", "Sandeep Joshi", "9826199001", "sandeep@annapurna.in",
                    "Dewas", "Malwa", "23", "23AAACA2222B1Z9", com.shreshth.erp.crm.LeadSource.FIELD_VISIT,
                    new BigDecimal("4000.000"), new BigDecimal("180000.00"), today.plusDays(1),
                    "Interested in 5kg Atta and 500g Besan monthly supply"
            ));
            crmService.updateStage(lead1.id(), new com.shreshth.erp.crm.CrmDtos.UpdateStageRequest(
                    com.shreshth.erp.crm.LeadStage.QUALIFIED, "Samples approved by store buyer"));
            crmService.logInteraction(new com.shreshth.erp.crm.CrmDtos.CreateInteractionRequest(
                    lead1.id(), null, com.shreshth.erp.crm.InteractionType.SAMPLE_SENT, today.minusDays(1),
                    "Delivered 5kg Atta and 500g Besan sample kit", "Liked flour fineness", today.plusDays(1)));

            var lead2 = crmService.createLead(new com.shreshth.erp.crm.CrmDtos.CreateLeadRequest(
                    "Vidisha Agro Distributors", "Neha Tiwari", "9826188776", "neha@vidishaagro.in",
                    "Vidisha", "Central MP", "23", null, com.shreshth.erp.crm.LeadSource.INDIAMART,
                    new BigDecimal("8000.000"), new BigDecimal("350000.00"), today.minusDays(1),
                    "Requested wholesale rate card & GST credit terms"
            ));
            crmService.updateStage(lead2.id(), new com.shreshth.erp.crm.CrmDtos.UpdateStageRequest(
                    com.shreshth.erp.crm.LeadStage.PROPOSAL_SENT, "Sent wholesale price list"));

            crmService.logInteraction(new com.shreshth.erp.crm.CrmDtos.CreateInteractionRequest(
                    null, cust1.getId(), com.shreshth.erp.crm.InteractionType.CALL, today,
                    "Confirmed next week replenishment for 500g Besan & 10kg Atta", "Schedule Monday dispatch", today.plusDays(3)));
        } finally {
            TenantContext.clear();
        }
    }

    private void seedSecondaryTenantUsers(Tenant tenant) {
        TenantContext.setTenantId(tenant.getId());
        try {
            accountingSeedService.ensureDefaultAccounts(tenant.getId());
            User admin = new User();
            admin.setTenantId(tenant.getId());
            admin.setUsername("admin");
            admin.setEmail("admin@aaravmills.in");
            admin.setFullName("Aarav Mill Admin");
            admin.setPasswordHash(passwordEncoder.encode("Password@123"));
            admin.setRole(Role.ADMIN);
            admin.setActive(true);
            userRepository.save(admin);
        } finally {
            TenantContext.clear();
        }
    }

    private Unit saveUnit(String code, String name, String conv) {
        Unit u = new Unit();
        u.setCode(code);
        u.setName(name);
        u.setConversionToKg(new BigDecimal(conv));
        return unitRepository.save(u);
    }

    private TaxRate saveTaxRate(String code, String name, String hsn, String cgst, String sgst, String igst) {
        TaxRate t = new TaxRate();
        t.setCode(code);
        t.setName(name);
        t.setHsnCode(hsn);
        t.setCgstPercent(new BigDecimal(cgst));
        t.setSgstPercent(new BigDecimal(sgst));
        t.setIgstPercent(new BigDecimal(igst));
        return taxRateRepository.save(t);
    }

    private Warehouse saveWarehouse(String code, String name, WarehouseType type, String addr, String cap) {
        Warehouse w = new Warehouse();
        w.setCode(code);
        w.setName(name);
        w.setWarehouseType(type);
        w.setAddress(addr);
        w.setCapacityKg(new BigDecimal(cap));
        return warehouseRepository.save(w);
    }

    private StorageLocation saveLocation(Warehouse wh, String code, String name, String type) {
        StorageLocation loc = new StorageLocation();
        loc.setWarehouse(wh);
        loc.setCode(code);
        loc.setName(name);
        loc.setLocationType(type);
        return locationRepository.save(loc);
    }

    private Farmer saveVendor(String code, String name, VendorType type, String gstin, String phone,
                              String village, String district, String state, String ob, int terms, String materials) {
        Farmer f = new Farmer();
        f.setCode(code);
        f.setName(name);
        f.setVendorType(type);
        f.setGstin(gstin);
        f.setPhone(phone);
        f.setVillage(village);
        f.setDistrict(district);
        f.setState(state);
        f.setOpeningBalance(new BigDecimal(ob));
        f.setPaymentTermsDays(terms);
        f.setMaterialsSupplied(materials);
        return farmerRepository.save(f);
    }

    private Customer saveCustomer(String code, String name, String trade, CustomerCategory category, String territory,
                                  String gstin, String stateCode, String phone, String credit, int terms) {
        Customer c = new Customer();
        c.setCode(code);
        c.setName(name);
        c.setTradeName(trade);
        c.setCustomerCategory(category);
        c.setTerritory(territory);
        c.setGstin(gstin);
        c.setStateCode(stateCode);
        c.setPhone(phone);
        c.setCreditLimit(new BigDecimal(credit));
        c.setPaymentTermsDays(terms);
        return customerRepository.save(c);
    }

    private Product saveProduct(String code, String name, ProductCategory cat, ItemType itemType,
                                String hsn, TaxRate tax, Unit unit, Integer shelfLife) {
        Product p = new Product();
        p.setCode(code);
        p.setName(name);
        p.setCategory(cat);
        p.setItemType(itemType);
        p.setHsnCode(hsn);
        p.setTaxRate(tax);
        p.setBaseUnit(unit);
        p.setShelfLifeDays(shelfLife);
        return productRepository.save(p);
    }

    private Sku saveSku(Product p, Unit u, String code, String name, String weight, String mrp, String price, String reorder) {
        Sku s = new Sku();
        s.setProduct(p);
        s.setUnit(u);
        s.setCode(code);
        s.setName(name);
        s.setPackWeightKg(new BigDecimal(weight));
        s.setMrp(new BigDecimal(mrp));
        s.setDefaultSellingPrice(new BigDecimal(price));
        s.setReorderLevelQty(new BigDecimal(reorder));
        return skuRepository.save(s);
    }

    private PriceListItem priceItem(Tenant t, PriceList pl, Sku sku, String price, String minQty) {
        PriceListItem item = new PriceListItem();
        item.setTenantId(t.getId());
        item.setPriceList(pl);
        item.setSku(sku);
        item.setUnitPrice(new BigDecimal(price));
        item.setMinOrderQty(new BigDecimal(minQty));
        return item;
    }
}
