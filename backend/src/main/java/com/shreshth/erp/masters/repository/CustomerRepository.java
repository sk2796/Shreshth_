package com.shreshth.erp.masters.repository;

import com.shreshth.erp.masters.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID>, JpaSpecificationExecutor<Customer> {
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
    boolean existsByTenantIdAndPhone(UUID tenantId, String phone);
    boolean existsByTenantIdAndPhoneAndIdNot(UUID tenantId, String phone, UUID id);
    Optional<Customer> findByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
