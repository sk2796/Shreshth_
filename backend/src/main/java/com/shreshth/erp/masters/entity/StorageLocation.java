package com.shreshth.erp.masters.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "storage_locations")
public class StorageLocation extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Column(name = "name", nullable = false, length = 140)
    private String name;

    @Column(name = "location_type", nullable = false, length = 30)
    private String locationType = "BIN";

    @Column(name = "active", nullable = false)
    private boolean active = true;

    public Warehouse getWarehouse() { return warehouse; }
    public void setWarehouse(Warehouse warehouse) { this.warehouse = warehouse; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLocationType() { return locationType; }
    public void setLocationType(String locationType) { this.locationType = locationType != null ? locationType : "BIN"; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
