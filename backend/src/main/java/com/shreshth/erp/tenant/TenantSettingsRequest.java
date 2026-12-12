package com.shreshth.erp.tenant;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TenantSettingsRequest(
        @NotBlank @Size(max = 180) String name,
        @Pattern(regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$", message = "Invalid GSTIN format")
        String gstin,
        @Pattern(regexp = "^$|^[0-9]{2}$", message = "State code must be 2 digits")
        String stateCode,
        @Size(max = 500) String address,
        @Pattern(regexp = "^$|^[0-9]{10}$", message = "Phone must be exactly 10 digits") String phone,
        @Email @Size(max = 160) String email,
        @NotNull @DecimalMin("50.000") @DecimalMax("100.000") @Digits(integer = 3, fraction = 3)
        BigDecimal expectedYieldMin,
        @NotNull @DecimalMin("50.000") @DecimalMax("100.000") @Digits(integer = 3, fraction = 3)
        BigDecimal expectedYieldMax
) {
}
