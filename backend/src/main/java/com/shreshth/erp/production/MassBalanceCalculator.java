package com.shreshth.erp.production;

import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.ScaleConstants;

import java.math.BigDecimal;

/**
 * Pure domain service enforcing wheat/grain milling mass balance:
 * input_kg = flour_kg + byproduct_kg + wastage_kg
 * wastage_kg is always computed by the system, never entered manually.
 */
public final class MassBalanceCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record Result(
            BigDecimal inputKg,
            BigDecimal flourKg,
            BigDecimal byproductKg,
            BigDecimal wastageKg,
            BigDecimal yieldPercent,
            boolean yieldAlert
    ) {}

    private MassBalanceCalculator() {
    }

    public static Result calculate(
            BigDecimal rawInputKg,
            BigDecimal rawFlourKg,
            BigDecimal rawByproductKg,
            BigDecimal expectedYieldMin,
            BigDecimal expectedYieldMax
    ) {
        BigDecimal inputKg = ScaleConstants.weight(rawInputKg);
        BigDecimal flourKg = ScaleConstants.weight(rawFlourKg != null ? rawFlourKg : BigDecimal.ZERO);
        BigDecimal byproductKg = ScaleConstants.weight(rawByproductKg != null ? rawByproductKg : BigDecimal.ZERO);

        if (inputKg == null || inputKg.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Actual input weight must be positive");
        }
        if (flourKg.compareTo(BigDecimal.ZERO) < 0 || byproductKg.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException.BusinessRuleViolationException("Output and by-product weights cannot be negative");
        }

        BigDecimal totalOutput = flourKg.add(byproductKg);
        if (totalOutput.compareTo(inputKg) > 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "Mass balance violation: total output (" + totalOutput
                            + " kg) cannot exceed input (" + inputKg + " kg)");
        }

        BigDecimal wastageKg = ScaleConstants.weight(inputKg.subtract(totalOutput));
        BigDecimal yieldPercent = flourKg.multiply(HUNDRED)
                .divide(inputKg, ScaleConstants.PERCENT_SCALE, ScaleConstants.ROUNDING_MODE);

        BigDecimal min = ScaleConstants.percent(expectedYieldMin);
        BigDecimal max = ScaleConstants.percent(expectedYieldMax);
        boolean alert = (min != null && yieldPercent.compareTo(min) < 0)
                || (max != null && yieldPercent.compareTo(max) > 0);

        return new Result(inputKg, flourKg, byproductKg, wastageKg, yieldPercent, alert);
    }
}
