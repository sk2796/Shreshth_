package com.shreshth.erp.accounting;

import com.shreshth.erp.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AccountingSeedService {

    private record DefaultAccount(String code, String name, AccountType type, String group, SystemAccountRole role) {}

    private static final List<DefaultAccount> DEFAULT_ACCOUNTS = List.of(
            new DefaultAccount("1100", "Raw Material Inventory", AccountType.ASSET, "Current Assets", SystemAccountRole.RAW_MATERIAL_INVENTORY),
            new DefaultAccount("1110", "Packaging Material Inventory", AccountType.ASSET, "Current Assets", SystemAccountRole.PACKAGING_INVENTORY),
            new DefaultAccount("1120", "Work In Progress (WIP)", AccountType.ASSET, "Current Assets", SystemAccountRole.WIP_INVENTORY),
            new DefaultAccount("1130", "Bulk Finished Goods Inventory", AccountType.ASSET, "Current Assets", SystemAccountRole.BULK_FG_INVENTORY),
            new DefaultAccount("1140", "Packed Finished Goods Inventory", AccountType.ASSET, "Current Assets", SystemAccountRole.PACKED_FG_INVENTORY),
            new DefaultAccount("1200", "Customer Receivables", AccountType.ASSET, "Current Assets", SystemAccountRole.CUSTOMER_RECEIVABLE),
            new DefaultAccount("1300", "Cash In Hand", AccountType.ASSET, "Cash & Bank", SystemAccountRole.CASH),
            new DefaultAccount("1310", "Primary Bank Account", AccountType.ASSET, "Cash & Bank", SystemAccountRole.BANK),
            new DefaultAccount("1400", "Eligible Input GST", AccountType.ASSET, "Tax Assets", SystemAccountRole.INPUT_GST),
            new DefaultAccount("2100", "Vendor Payables", AccountType.LIABILITY, "Current Liabilities", SystemAccountRole.VENDOR_PAYABLE),
            new DefaultAccount("2200", "Output GST Payable", AccountType.LIABILITY, "Current Liabilities", SystemAccountRole.OUTPUT_GST),
            new DefaultAccount("3100", "Owner Capital", AccountType.EQUITY, "Capital", null),
            new DefaultAccount("4100", "Sales Revenue (General)", AccountType.REVENUE, "Sales", SystemAccountRole.SALES_REVENUE),
            new DefaultAccount("4110", "Sales - Atta", AccountType.REVENUE, "Sales", null),
            new DefaultAccount("4120", "Sales - Besan", AccountType.REVENUE, "Sales", null),
            new DefaultAccount("4130", "Sales - Sattu", AccountType.REVENUE, "Sales", null),
            new DefaultAccount("4140", "Sales - Sooji & Maida", AccountType.REVENUE, "Sales", null),
            new DefaultAccount("4150", "Sales - Masalas", AccountType.REVENUE, "Sales", null),
            new DefaultAccount("5100", "Cost of Goods Sold (COGS)", AccountType.EXPENSE, "Direct Costs", SystemAccountRole.COGS),
            new DefaultAccount("5200", "Direct Processing & Job-Work Cost", AccountType.EXPENSE, "Direct Costs", SystemAccountRole.DIRECT_COST),
            new DefaultAccount("5300", "Inventory Variance & Adjustment", AccountType.EXPENSE, "Direct Costs", SystemAccountRole.INVENTORY_ADJUSTMENT),
            new DefaultAccount("6100", "Operating Expenses", AccountType.EXPENSE, "Operating Expenses", SystemAccountRole.OPERATING_EXPENSE)
    );

    private final LedgerAccountRepository accountRepository;

    public AccountingSeedService(LedgerAccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional
    public void ensureDefaultAccounts(UUID tenantId) {
        for (DefaultAccount def : DEFAULT_ACCOUNTS) {
            if (!accountRepository.existsByTenantIdAndCodeIgnoreCase(tenantId, def.code())) {
                LedgerAccount acc = new LedgerAccount();
                acc.setTenantId(tenantId);
                acc.setCode(def.code());
                acc.setName(def.name());
                acc.setAccountType(def.type());
                acc.setAccountGroup(def.group());
                acc.setSystemRole(def.role());
                acc.setSystem(true);
                acc.setActive(true);
                accountRepository.save(acc);
            }
        }
    }

    @Transactional
    public LedgerAccount requireSystemAccount(SystemAccountRole role) {
        UUID tenantId = TenantContext.getRequiredTenantId();
        return accountRepository.findFirstByTenantIdAndSystemRole(tenantId, role)
                .orElseGet(() -> {
                    ensureDefaultAccounts(tenantId);
                    return accountRepository.findFirstByTenantIdAndSystemRole(tenantId, role)
                            .orElseThrow(() -> new IllegalStateException("Missing system account role: " + role));
                });
    }
}
