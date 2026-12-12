package com.shreshth.erp.sales.service;

import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.ScaleConstants;
import com.shreshth.erp.masters.entity.TaxRate;

import java.math.BigDecimal;

/**
 * Pure GST tax & discount calculator using BigDecimal (scale 2 for money, scale 3 for rates).
 */
public final class GstCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public record LineTaxResult(
            BigDecimal grossAmount,
            BigDecimal discountAmount,
            BigDecimal taxableAmount,
            BigDecimal cgstAmount,
            BigDecimal sgstAmount,
            BigDecimal igstAmount,
            BigDecimal totalTax,
            BigDecimal lineTotal
    ) {}

    private GstCalculator() {
    }

    public static boolean isInterState(String sellerStateCode, String buyerStateCode) {
        if (sellerStateCode == null || sellerStateCode.isBlank()
                || buyerStateCode == null || buyerStateCode.isBlank()) {
            return false;
        }
        return !sellerStateCode.trim().equalsIgnoreCase(buyerStateCode.trim());
    }

    public static LineTaxResult computeLine(
            int packs,
            BigDecimal unitRate,
            BigDecimal discountPct,
            TaxRate taxRate,
            boolean interState
    ) {
        if (packs <= 0) {
            throw new DomainException.BusinessRuleViolationException("Line pack quantity must be positive");
        }
        BigDecimal rate = ScaleConstants.money(unitRate != null ? unitRate : BigDecimal.ZERO);
        if (rate.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException.BusinessRuleViolationException("Unit rate cannot be negative");
        }
        BigDecimal disc = ScaleConstants.percent(discountPct != null ? discountPct : BigDecimal.ZERO);
        if (disc.compareTo(BigDecimal.ZERO) < 0 || disc.compareTo(HUNDRED) > 0) {
            throw new DomainException.BusinessRuleViolationException("Discount percent must be between 0 and 100");
        }

        BigDecimal gross = ScaleConstants.money(rate.multiply(BigDecimal.valueOf(packs)));
        BigDecimal discountAmount = ScaleConstants.money(
                gross.multiply(disc).divide(HUNDRED, ScaleConstants.MONEY_SCALE + 2, ScaleConstants.ROUNDING_MODE));
        BigDecimal taxable = ScaleConstants.money(gross.subtract(discountAmount));

        BigDecimal cgst = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal sgst = ScaleConstants.money(BigDecimal.ZERO);
        BigDecimal igst = ScaleConstants.money(BigDecimal.ZERO);

        if (interState) {
            igst = ScaleConstants.money(
                    taxable.multiply(taxRate.getIgstPercent()).divide(HUNDRED, ScaleConstants.MONEY_SCALE + 2, ScaleConstants.ROUNDING_MODE));
        } else {
            cgst = ScaleConstants.money(
                    taxable.multiply(taxRate.getCgstPercent()).divide(HUNDRED, ScaleConstants.MONEY_SCALE + 2, ScaleConstants.ROUNDING_MODE));
            sgst = ScaleConstants.money(
                    taxable.multiply(taxRate.getSgstPercent()).divide(HUNDRED, ScaleConstants.MONEY_SCALE + 2, ScaleConstants.ROUNDING_MODE));
        }

        BigDecimal totalTax = ScaleConstants.money(cgst.add(sgst).add(igst));
        BigDecimal lineTotal = ScaleConstants.money(taxable.add(totalTax));
        return new LineTaxResult(gross, discountAmount, taxable, cgst, sgst, igst, totalTax, lineTotal);
    }
}
