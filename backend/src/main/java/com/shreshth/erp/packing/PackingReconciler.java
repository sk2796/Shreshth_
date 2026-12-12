package com.shreshth.erp.packing;

import com.shreshth.erp.common.DomainException;
import com.shreshth.erp.common.ScaleConstants;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure domain calculator for bulk-to-packet mass reconciliation and packaging material accountability.
 * Reused across both in-house packing and outsourced packaging job-work.
 */
public final class PackingReconciler {

    /**
     * Default bulk packing loss tolerance percentage (1.500%) above which an approval alert is triggered.
     */
    public static final BigDecimal DEFAULT_MAX_LOSS_PERCENT = new BigDecimal("1.500");

    public record ReconciliationResult(
            int expectedPackCount,
            int actualPackCount,
            BigDecimal packedEquivalentKg,
            BigDecimal remainingBulkKg,
            BigDecimal packingLossKg,
            BigDecimal lossPercent,
            boolean lossAlert
    ) {}

    public record MaterialBalance(
            BigDecimal issuedQty,
            BigDecimal usedQty,
            BigDecimal returnedQty,
            BigDecimal damagedQty
    ) {}

    private PackingReconciler() {
    }

    /**
     * Reconciles issued bulk weight against packed packets and leftover bulk.
     * Enforces packedEquivalentKg + remainingBulkKg <= bulkIssuedKg so packing loss is never negative.
     */
    public static ReconciliationResult reconcileBulk(
            BigDecimal bulkIssuedKg,
            BigDecimal packWeightKg,
            int actualPackCount,
            BigDecimal remainingBulkKg
    ) {
        BigDecimal issued = ScaleConstants.weight(bulkIssuedKg);
        BigDecimal unitWeight = ScaleConstants.weight(packWeightKg);
        BigDecimal leftover = ScaleConstants.weight(remainingBulkKg != null ? remainingBulkKg : BigDecimal.ZERO);

        if (issued == null || issued.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Bulk issued weight must be positive");
        }
        if (unitWeight == null || unitWeight.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException.BusinessRuleViolationException("Pack weight must be positive");
        }
        if (actualPackCount < 0) {
            throw new DomainException.BusinessRuleViolationException("Actual pack count cannot be negative");
        }
        if (leftover.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException.BusinessRuleViolationException("Remaining bulk weight cannot be negative");
        }

        int expectedPacks = issued.divide(unitWeight, 0, RoundingMode.FLOOR).intValueExact();
        BigDecimal packedEq = ScaleConstants.weight(unitWeight.multiply(BigDecimal.valueOf(actualPackCount)));
        BigDecimal accounted = packedEq.add(leftover);

        if (accounted.compareTo(issued) > 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "Packed weight (" + packedEq + " kg) plus remaining bulk (" + leftover
                            + " kg) exceeds bulk issued (" + issued + " kg)");
        }

        BigDecimal lossKg = ScaleConstants.weight(issued.subtract(accounted));
        BigDecimal lossPct = ScaleConstants.percent(
                lossKg.multiply(new BigDecimal("100"))
                        .divide(issued, ScaleConstants.WEIGHT_SCALE + 2, ScaleConstants.ROUNDING_MODE)
        );
        boolean lossAlert = lossPct.compareTo(DEFAULT_MAX_LOSS_PERCENT) > 0;

        return new ReconciliationResult(expectedPacks, actualPackCount, packedEq, leftover, lossKg, lossPct, lossAlert);
    }

    /**
     * Validates that packaging consumables satisfy used + returned + damaged == issued exactly.
     * Prevents silent write-offs of printed pouches, rolls, labels, or cartons.
     */
    public static MaterialBalance validatePackagingBalance(
            BigDecimal issuedQty,
            BigDecimal usedQty,
            BigDecimal returnedQty,
            BigDecimal damagedQty
    ) {
        BigDecimal issued = ScaleConstants.weight(issuedQty);
        BigDecimal used = ScaleConstants.weight(usedQty != null ? usedQty : BigDecimal.ZERO);
        BigDecimal returned = ScaleConstants.weight(returnedQty != null ? returnedQty : BigDecimal.ZERO);
        BigDecimal damaged = ScaleConstants.weight(damagedQty != null ? damagedQty : BigDecimal.ZERO);

        if (used.compareTo(BigDecimal.ZERO) < 0
                || returned.compareTo(BigDecimal.ZERO) < 0
                || damaged.compareTo(BigDecimal.ZERO) < 0) {
            throw new DomainException.BusinessRuleViolationException("Packaging quantities cannot be negative");
        }

        BigDecimal sum = ScaleConstants.weight(used.add(returned).add(damaged));
        if (sum.compareTo(issued) != 0) {
            throw new DomainException.BusinessRuleViolationException(
                    "Packaging reconciliation mismatch: used (" + used + ") + returned (" + returned
                            + ") + damaged (" + damaged + ") = " + sum + " must equal issued (" + issued + ")");
        }
        return new MaterialBalance(issued, used, returned, damaged);
    }
}
