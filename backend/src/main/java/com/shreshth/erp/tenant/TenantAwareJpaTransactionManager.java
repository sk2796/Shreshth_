package com.shreshth.erp.tenant;

import com.shreshth.erp.common.BaseTenantEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.Session;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Automatically enables the Hibernate tenantFilter on every JPA transaction
 * whenever TenantContext holds a tenant UUID.
 */
public class TenantAwareJpaTransactionManager extends JpaTransactionManager {

    public TenantAwareJpaTransactionManager(EntityManagerFactory emf) {
        super(emf);
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
        super.doBegin(transaction, definition);
        TenantContext.getCurrentTenantId().ifPresent(tenantId -> {
            EntityManagerFactory emf = getEntityManagerFactory();
            if (emf == null) {
                return;
            }
            EntityManagerHolder holder = (EntityManagerHolder) TransactionSynchronizationManager.getResource(emf);
            if (holder != null) {
                EntityManager em = holder.getEntityManager();
                Session session = em.unwrap(Session.class);
                session.enableFilter(BaseTenantEntity.TENANT_FILTER_NAME)
                        .setParameter(BaseTenantEntity.TENANT_ID_PARAM, tenantId);
            }
        });
    }
}
