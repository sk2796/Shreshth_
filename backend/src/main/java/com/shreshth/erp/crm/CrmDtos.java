package com.shreshth.erp.crm;

import com.shreshth.erp.masters.entity.CustomerCategory;
import com.shreshth.erp.sales.dto.SalesDtos;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class CrmDtos {

    private CrmDtos() {
    }

    public record CreateLeadRequest(
            @NotBlank @Size(max = 180) String companyName,
            @NotBlank @Size(max = 140) String contactPerson,
            @NotBlank @Pattern(regexp = "^[0-9]{10}$", message = "Phone must be exactly 10 digits") String phone,
            @Email @Size(max = 160) String email,
            @Size(max = 100) String city,
            @Size(max = 100) String territory,
            @Pattern(regexp = "^$|^[0-9]{2}$") String stateCode,
            @Pattern(regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$") String gstin,
            LeadSource source,
            @DecimalMin("0.000") @Digits(integer = 12, fraction = 3) BigDecimal expectedMonthlyKg,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal expectedMonthlyValue,
            LocalDate nextFollowUpDate,
            @Size(max = 500) String notes
    ) {}

    public record UpdateStageRequest(
            @NotNull LeadStage stage,
            @Size(max = 500) String notes
    ) {}

    public record ConvertLeadRequest(
            @Size(max = 30) String customerCode,
            CustomerCategory customerCategory,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal creditLimit,
            @Min(0) int paymentTermsDays
    ) {}

    public record CreateInteractionRequest(
            UUID leadId,
            UUID customerId,
            @NotNull InteractionType interactionType,
            @NotNull LocalDate interactionDate,
            @NotBlank @Size(max = 400) String summary,
            @Size(max = 200) String outcome,
            LocalDate nextFollowUpDate
    ) {}

    public record LeadDto(
            UUID id,
            String leadCode,
            String companyName,
            String contactPerson,
            String phone,
            String email,
            String city,
            String territory,
            String stateCode,
            String gstin,
            LeadSource source,
            LeadStage stage,
            BigDecimal expectedMonthlyKg,
            BigDecimal expectedMonthlyValue,
            String ownerUsername,
            LocalDate nextFollowUpDate,
            UUID convertedCustomerId,
            String convertedCustomerCode,
            Instant convertedAt,
            String notes
    ) {}

    public record InteractionDto(
            UUID id,
            UUID leadId,
            String leadCode,
            UUID customerId,
            String customerName,
            InteractionType interactionType,
            LocalDate interactionDate,
            String summary,
            String outcome,
            LocalDate nextFollowUpDate,
            String loggedBy
    ) {}

    public record FollowUpDto(
            String targetType,
            UUID targetId,
            String targetName,
            String phone,
            String stageOrCategory,
            LocalDate followUpDate,
            boolean overdue,
            String contextNote
    ) {}

    public record Customer360Dto(
            UUID customerId,
            String customerCode,
            String customerName,
            CustomerCategory category,
            BigDecimal creditLimit,
            BigDecimal currentOutstanding,
            List<InteractionDto> interactions,
            List<SalesDtos.SalesOrderDto> recentOrders,
            List<SalesDtos.SalesInvoiceDto> recentInvoices
    ) {}
}
