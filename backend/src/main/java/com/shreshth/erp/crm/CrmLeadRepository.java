package com.shreshth.erp.crm;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface CrmLeadRepository extends JpaRepository<CrmLead, UUID>, JpaSpecificationExecutor<CrmLead> {
    long countByTenantId(UUID tenantId);
    List<CrmLead> findByNextFollowUpDateIsNotNullOrderByNextFollowUpDateAsc();
}
