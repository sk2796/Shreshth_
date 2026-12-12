package com.shreshth.erp.masters.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "units")
public class Unit extends BaseTenantEntity {

    @Column(name = "code", nullable = false, length = 20)
    private String code;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "conversion_to_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal conversionToKg = new BigDecimal("1.000");

    @Column(name = "active", nullable = false)
    private boolean active = true;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getConversionToKg() {
        return conversionToKg;
    }

    public void setConversionToKg(BigDecimal conversionToKg) {
        this.conversionToKg = ScaleConstants.weight(conversionToKg);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
