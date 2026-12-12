package com.shreshth.erp.procurement.entity;

import com.shreshth.erp.common.BaseTenantEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "purchase_indents")
public class PurchaseIndent extends BaseTenantEntity {

    @Column(name = "indent_no", nullable = false, length = 40)
    private String indentNo;

    @Column(name = "indent_date", nullable = false)
    private LocalDate indentDate;

    @Column(name = "required_by")
    private LocalDate requiredBy;

    @Column(name = "department", nullable = false, length = 60)
    private String department;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "OPEN";

    @Column(name = "remarks", length = 300)
    private String remarks;

    @OneToMany(mappedBy = "indent", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PurchaseIndentLine> lines = new ArrayList<>();

    public String getIndentNo() { return indentNo; }
    public void setIndentNo(String indentNo) { this.indentNo = indentNo; }
    public LocalDate getIndentDate() { return indentDate; }
    public void setIndentDate(LocalDate indentDate) { this.indentDate = indentDate; }
    public LocalDate getRequiredBy() { return requiredBy; }
    public void setRequiredBy(LocalDate requiredBy) { this.requiredBy = requiredBy; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public List<PurchaseIndentLine> getLines() { return lines; }
    public void setLines(List<PurchaseIndentLine> lines) { this.lines = lines; }
}
