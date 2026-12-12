package com.shreshth.erp.boms;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Sku;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "boms")
public class Bom extends BaseTenantEntity {

    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "bom_type", nullable = false, length = 20)
    private BomType bomType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "output_sku_id", nullable = false)
    private Sku outputSku;

    @Column(name = "output_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal outputQty = new BigDecimal("100.000");

    @Column(name = "expected_yield_percent", nullable = false, precision = 6, scale = 3)
    private BigDecimal expectedYieldPercent = new BigDecimal("98.000");

    @Column(name = "version_no", nullable = false)
    private int versionNo = 1;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BomComponent> components = new ArrayList<>();

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BomType getBomType() { return bomType; }
    public void setBomType(BomType bomType) { this.bomType = bomType; }
    public Sku getOutputSku() { return outputSku; }
    public void setOutputSku(Sku outputSku) { this.outputSku = outputSku; }
    public BigDecimal getOutputQty() { return outputQty; }
    public void setOutputQty(BigDecimal outputQty) { this.outputQty = ScaleConstants.weight(outputQty); }
    public BigDecimal getExpectedYieldPercent() { return expectedYieldPercent; }
    public void setExpectedYieldPercent(BigDecimal expectedYieldPercent) { this.expectedYieldPercent = ScaleConstants.percent(expectedYieldPercent); }
    public int getVersionNo() { return versionNo; }
    public void setVersionNo(int versionNo) { this.versionNo = versionNo; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<BomComponent> getComponents() { return components; }
    public void setComponents(List<BomComponent> components) { this.components = components; }
}
