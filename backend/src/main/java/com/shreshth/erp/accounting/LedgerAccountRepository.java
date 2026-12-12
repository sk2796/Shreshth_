package com.shreshth.erp.accounting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface LedgerAccountRepository extends JpaRepository<LedgerAccount, UUID>, JpaSpecificationExecutor<LedgerAccount> {
    Optional<LedgerAccount> findFirstByTenantIdAndSystemRole(UUID tenantId, SystemAccountRole systemRole);
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
