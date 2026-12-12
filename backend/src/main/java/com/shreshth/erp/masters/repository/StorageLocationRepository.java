package com.shreshth.erp.masters.repository;

import com.shreshth.erp.masters.entity.StorageLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface StorageLocationRepository extends JpaRepository<StorageLocation, UUID>, JpaSpecificationExecutor<StorageLocation> {
    boolean existsByTenantIdAndWarehouseIdAndCodeIgnoreCase(UUID tenantId, UUID warehouseId, String code);
}
