package com.shreshth.erp.procurement.entity;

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
@Table(name = "purchase_indent_lines")
public class PurchaseIndentLine extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "indent_id", nullable = false)
    private PurchaseIndent indent;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private Sku sku;

    @Column(name = "requested_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal requestedQty;

    @Column(name = "ordered_qty", nullable = false, precision = 15, scale = 3)
    private BigDecimal orderedQty = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "remarks", length = 250)
    private String remarks;

    public PurchaseIndent getIndent() { return indent; }
    public void setIndent(PurchaseIndent indent) { this.indent = indent; }
    public Sku getSku() { return sku; }
    public void setSku(Sku sku) { this.sku = sku; }
    public BigDecimal getRequestedQty() { return requestedQty; }
    public void setRequestedQty(BigDecimal requestedQty) { this.requestedQty = ScaleConstants.weight(requestedQty); }
    public BigDecimal getOrderedQty() { return orderedQty; }
    public void setOrderedQty(BigDecimal orderedQty) { this.orderedQty = ScaleConstants.weight(orderedQty); }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
