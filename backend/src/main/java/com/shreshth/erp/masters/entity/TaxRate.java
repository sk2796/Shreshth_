package com.shreshth.erp.masters.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "tax_rates")
public class TaxRate extends BaseTenantEntity {

    @Column(name = "code", nullable = false, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "hsn_code", nullable = false, length = 12)
    private String hsnCode;

    @Column(name = "cgst_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal cgstPercent = BigDecimal.ZERO;

    @Column(name = "sgst_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal sgstPercent = BigDecimal.ZERO;

    @Column(name = "igst_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal igstPercent = BigDecimal.ZERO;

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

    public String getHsnCode() {
        return hsnCode;
    }

    public void setHsnCode(String hsnCode) {
        this.hsnCode = hsnCode;
    }

    public BigDecimal getCgstPercent() {
        return cgstPercent;
    }

    public void setCgstPercent(BigDecimal cgstPercent) {
        this.cgstPercent = ScaleConstants.percent(cgstPercent);
    }

    public BigDecimal getSgstPercent() {
        return sgstPercent;
    }

    public void setSgstPercent(BigDecimal sgstPercent) {
        this.sgstPercent = ScaleConstants.percent(sgstPercent);
    }

    public BigDecimal getIgstPercent() {
        return igstPercent;
    }

    public void setIgstPercent(BigDecimal igstPercent) {
        this.igstPercent = ScaleConstants.percent(igstPercent);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
