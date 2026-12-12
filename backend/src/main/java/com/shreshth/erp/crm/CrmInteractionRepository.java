package com.shreshth.erp.crm;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface CrmInteractionRepository extends JpaRepository<CrmInteraction, UUID>, JpaSpecificationExecutor<CrmInteraction> {
    List<CrmInteraction> findByCustomerIdOrderByInteractionDateDesc(UUID customerId);
    List<CrmInteraction> findByLeadIdOrderByInteractionDateDesc(UUID leadId);
}
