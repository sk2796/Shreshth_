package com.shreshth.erp.sales.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Sku;
import com.shreshth.erp.masters.entity.TaxRate;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "sales_order_lines")
public class SalesOrderLine extends BaseTenantEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_id", nullable = false)
    private SalesOrder salesOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private Sku sku;

    @Column(name = "ordered_packs", nullable = false)
    private int orderedPacks;

    @Column(name = "dispatched_packs", nullable = false)
    private int dispatchedPacks = 0;

    @Column(name = "invoiced_packs", nullable = false)
    private int invoicedPacks = 0;

    @Column(name = "unit_rate", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitRate;

    @Column(name = "discount_pct", nullable = false, precision = 6, scale = 3)
    private BigDecimal discountPct = ScaleConstants.percent(BigDecimal.ZERO);

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tax_rate_id", nullable = false)
    private TaxRate taxRate;

    @Column(name = "taxable_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxableAmount;

    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount;

    @Column(name = "line_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineTotal;

    public SalesOrder getSalesOrder() { return salesOrder; }
    public void setSalesOrder(SalesOrder salesOrder) { this.salesOrder = salesOrder; }
    public Sku getSku() { return sku; }
    public void setSku(Sku sku) { this.sku = sku; }
    public int getOrderedPacks() { return orderedPacks; }
    public void setOrderedPacks(int orderedPacks) { this.orderedPacks = orderedPacks; }
    public int getDispatchedPacks() { return dispatchedPacks; }
    public void setDispatchedPacks(int dispatchedPacks) { this.dispatchedPacks = dispatchedPacks; }
    public int getInvoicedPacks() { return invoicedPacks; }
    public void setInvoicedPacks(int invoicedPacks) { this.invoicedPacks = invoicedPacks; }
    public BigDecimal getUnitRate() { return unitRate; }
    public void setUnitRate(BigDecimal unitRate) { this.unitRate = ScaleConstants.money(unitRate); }
    public BigDecimal getDiscountPct() { return discountPct; }
    public void setDiscountPct(BigDecimal discountPct) { this.discountPct = ScaleConstants.percent(discountPct); }
    public TaxRate getTaxRate() { return taxRate; }
    public void setTaxRate(TaxRate taxRate) { this.taxRate = taxRate; }
    public BigDecimal getTaxableAmount() { return taxableAmount; }
    public void setTaxableAmount(BigDecimal taxableAmount) { this.taxableAmount = ScaleConstants.money(taxableAmount); }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = ScaleConstants.money(taxAmount); }
    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = ScaleConstants.money(lineTotal); }
}
