package com.shreshth.erp.tenant;

import com.shreshth.erp.common.BaseAuditableEntity;
import com.shreshth.erp.common.ScaleConstants;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "tenants")
public class Tenant extends BaseAuditableEntity {

    @Column(name = "code", nullable = false, unique = true, length = 40)
    private String code;

    @Column(name = "name", nullable = false, length = 180)
    private String name;

    @Column(name = "gstin", length = 15)
    private String gstin;

    @Column(name = "state_code", length = 2)
    private String stateCode;

    @Column(name = "address", length = 500)
    private String address;

    @Column(name = "phone", length = 20)
    private String phone;

    @Column(name = "email", length = 160)
    private String email;

    @Column(name = "expected_yield_min", nullable = false, precision = 6, scale = 3)
    private BigDecimal expectedYieldMin = new BigDecimal("96.000");

    @Column(name = "expected_yield_max", nullable = false, precision = 6, scale = 3)
    private BigDecimal expectedYieldMax = new BigDecimal("98.000");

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

    public String getGstin() {
        return gstin;
    }

    public void setGstin(String gstin) {
        this.gstin = gstin;
    }

    public String getStateCode() {
        return stateCode;
    }

    public void setStateCode(String stateCode) {
        this.stateCode = stateCode;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public BigDecimal getExpectedYieldMin() {
        return expectedYieldMin;
    }

    public void setExpectedYieldMin(BigDecimal expectedYieldMin) {
        this.expectedYieldMin = ScaleConstants.percent(expectedYieldMin);
    }

    public BigDecimal getExpectedYieldMax() {
        return expectedYieldMax;
    }

    public void setExpectedYieldMax(BigDecimal expectedYieldMax) {
        this.expectedYieldMax = ScaleConstants.percent(expectedYieldMax);
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
