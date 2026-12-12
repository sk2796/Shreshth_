package com.shreshth.erp.crm;

import com.shreshth.erp.common.BaseTenantEntity;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.Customer;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "crm_leads")
public class CrmLead extends BaseTenantEntity {

    @Column(name = "lead_code", nullable = false, length = 40)
    private String leadCode;

    @Column(name = "company_name", nullable = false, length = 180)
    private String companyName;

    @Column(name = "contact_person", nullable = false, length = 140)
    private String contactPerson;

    @Column(name = "phone", nullable = false, length = 20)
    private String phone;

    @Column(name = "email", length = 160)
    private String email;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "territory", length = 100)
    private String territory;

    @Column(name = "state_code", length = 2)
    private String stateCode;

    @Column(name = "gstin", length = 15)
    private String gstin;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 30)
    private LeadSource source = LeadSource.FIELD_VISIT;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage", nullable = false, length = 30)
    private LeadStage stage = LeadStage.NEW;

    @Column(name = "expected_monthly_kg", nullable = false, precision = 15, scale = 3)
    private BigDecimal expectedMonthlyKg = ScaleConstants.weight(BigDecimal.ZERO);

    @Column(name = "expected_monthly_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal expectedMonthlyValue = ScaleConstants.money(BigDecimal.ZERO);

    @Column(name = "owner_username", length = 120)
    private String ownerUsername;

    @Column(name = "next_follow_up_date")
    private LocalDate nextFollowUpDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "converted_customer_id")
    private Customer convertedCustomer;

    @Column(name = "converted_at")
    private Instant convertedAt;

    @Column(name = "notes", length = 500)
    private String notes;

    public String getLeadCode() { return leadCode; }
    public void setLeadCode(String leadCode) { this.leadCode = leadCode; }
    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }
    public String getContactPerson() { return contactPerson; }
    public void setContactPerson(String contactPerson) { this.contactPerson = contactPerson; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getTerritory() { return territory; }
    public void setTerritory(String territory) { this.territory = territory; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public LeadSource getSource() { return source; }
    public void setSource(LeadSource source) { this.source = source != null ? source : LeadSource.FIELD_VISIT; }
    public LeadStage getStage() { return stage; }
    public void setStage(LeadStage stage) { this.stage = stage != null ? stage : LeadStage.NEW; }
    public BigDecimal getExpectedMonthlyKg() { return expectedMonthlyKg; }
    public void setExpectedMonthlyKg(BigDecimal expectedMonthlyKg) { this.expectedMonthlyKg = ScaleConstants.weight(expectedMonthlyKg); }
    public BigDecimal getExpectedMonthlyValue() { return expectedMonthlyValue; }
    public void setExpectedMonthlyValue(BigDecimal expectedMonthlyValue) { this.expectedMonthlyValue = ScaleConstants.money(expectedMonthlyValue); }
    public String getOwnerUsername() { return ownerUsername; }
    public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
    public LocalDate getNextFollowUpDate() { return nextFollowUpDate; }
    public void setNextFollowUpDate(LocalDate nextFollowUpDate) { this.nextFollowUpDate = nextFollowUpDate; }
    public Customer getConvertedCustomer() { return convertedCustomer; }
    public void setConvertedCustomer(Customer convertedCustomer) { this.convertedCustomer = convertedCustomer; }
    public Instant getConvertedAt() { return convertedAt; }
    public void setConvertedAt(Instant convertedAt) { this.convertedAt = convertedAt; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
