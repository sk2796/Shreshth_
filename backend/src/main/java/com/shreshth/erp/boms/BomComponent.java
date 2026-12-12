package com.shreshth.erp.boms;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Sku;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "bom_components")
public class BomComponent extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bom_id", nullable = false)
    private Bom bom;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "component_sku_id", nullable = false)
    private Sku componentSku;

    @Column(name = "qty_per_batch", nullable = false, precision = 15, scale = 3)
    private BigDecimal qtyPerBatch;

    @Column(name = "is_packaging", nullable = false)
    private boolean packaging = false;

    @Column(name = "notes", length = 250)
    private String notes;

    public Bom getBom() { return bom; }
    public void setBom(Bom bom) { this.bom = bom; }
    public Sku getComponentSku() { return componentSku; }
    public void setComponentSku(Sku componentSku) { this.componentSku = componentSku; }
    public BigDecimal getQtyPerBatch() { return qtyPerBatch; }
    public void setQtyPerBatch(BigDecimal qtyPerBatch) { this.qtyPerBatch = ScaleConstants.weight(qtyPerBatch); }
    public boolean isPackaging() { return packaging; }
    public void setPackaging(boolean packaging) { this.packaging = packaging; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
