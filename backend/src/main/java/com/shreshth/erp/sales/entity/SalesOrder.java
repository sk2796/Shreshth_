package com.shreshth.erp.sales.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Customer;
import com.shreshth.erp.masters.entity.PriceList;
import com.shreshth.erp.masters.entity.Warehouse;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales_orders")
public class SalesOrder extends BaseTenantEntity {

    @Column(name = "order_no", nullable = false, length = 40)
    private String orderNo;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "expected_dispatch_date")
    private LocalDate expectedDispatchDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quotation_id")
    private Quotation quotation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "price_list_id")
    private PriceList priceList;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "warehouse_id", nullable = false)
    private Warehouse warehouse;

    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "discount_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal discountAmount = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "credit_override_pending", nullable = false)
    private boolean creditOverridePending = false;

    @Column(name = "credit_override_approved", nullable = false)
    private boolean creditOverrideApproved = false;

    @Column(name = "discount_override_pending", nullable = false)
    private boolean discountOverridePending = false;

    @Column(name = "status", nullable = false, length = 25)
    private String status = "DRAFT";

    @Column(name = "remarks", length = 300)
    private String remarks;

    @OneToMany(mappedBy = "salesOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SalesOrderLine> lines = new ArrayList<>();

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }
    public LocalDate getExpectedDispatchDate() { return expectedDispatchDate; }
    public void setExpectedDispatchDate(LocalDate expectedDispatchDate) { this.expectedDispatchDate = expectedDispatchDate; }
    public Customer getCustomer() { return customer; }
    public void setCustomer(Customer customer) { this.customer = customer; }
    public Quotation getQuotation() { return quotation; }
    public void setQuotation(Quotation quotation) { this.quotation = quotation; }
    public PriceList getPriceList() { return priceList; }
    public void setPriceList(PriceList priceList) { this.priceList = priceList; }
    public Warehouse getWarehouse() { return warehouse; }
    public void setWarehouse(Warehouse warehouse) { this.warehouse = warehouse; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = ScaleConstants.money(subtotal); }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = ScaleConstants.money(discountAmount); }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = ScaleConstants.money(taxAmount); }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = ScaleConstants.money(totalAmount); }
    public boolean isCreditOverridePending() { return creditOverridePending; }
    public void setCreditOverridePending(boolean creditOverridePending) { this.creditOverridePending = creditOverridePending; }
    public boolean isCreditOverrideApproved() { return creditOverrideApproved; }
    public void setCreditOverrideApproved(boolean creditOverrideApproved) { this.creditOverrideApproved = creditOverrideApproved; }
    public boolean isDiscountOverridePending() { return discountOverridePending; }
    public void setDiscountOverridePending(boolean discountOverridePending) { this.discountOverridePending = discountOverridePending; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<SalesOrderLine> getLines() { return lines; }
    public void setLines(List<SalesOrderLine> lines) { this.lines = lines; }
}
