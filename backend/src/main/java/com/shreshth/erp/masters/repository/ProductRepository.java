package com.shreshth.erp.masters.repository;

import com.shreshth.erp.masters.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {
    boolean existsByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
    Optional<Product> findByTenantIdAndCodeIgnoreCase(UUID tenantId, String code);
}
