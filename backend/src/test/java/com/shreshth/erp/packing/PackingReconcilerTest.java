package com.shreshth.erp.packing;

import com.shreshth.erp.common.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PackingReconcilerTest {

    @Test
    void computesExpectedPacksLossAndPercentageWithinTolerance() {
        var res = PackingReconciler.reconcileBulk(
                new BigDecimal("250.000"),
                new BigDecimal("0.500"),
                496,
                BigDecimal.ZERO
        );

        assertThat(res.expectedPackCount()).isEqualTo(500);
        assertThat(res.actualPackCount()).isEqualTo(496);
        assertThat(res.packedEquivalentKg()).isEqualByComparingTo("248.000");
        assertThat(res.packingLossKg()).isEqualByComparingTo("2.000");
        assertThat(res.lossPercent()).isEqualByComparingTo("0.800");
        assertThat(res.lossAlert()).isFalse();
    }

    @Test
    void flagsLossAlertWhenExceedingToleranceAndRejectsOutputExceedingInput() {
        var alertRes = PackingReconciler.reconcileBulk(
                new BigDecimal("100.000"),
                new BigDecimal("5.000"),
                19,
                BigDecimal.ZERO
        );
        assertThat(alertRes.packingLossKg()).isEqualByComparingTo("5.000");
        assertThat(alertRes.lossPercent()).isEqualByComparingTo("5.000");
        assertThat(alertRes.lossAlert()).isTrue();

        assertThatThrownBy(() -> PackingReconciler.reconcileBulk(
                new BigDecimal("100.000"),
                new BigDecimal("5.000"),
                20,
                new BigDecimal("1.000")
        )).isInstanceOf(DomainException.BusinessRuleViolationException.class);
    }

    @Test
    void enforcesExactPackagingConsumableBalance() {
        var ok = PackingReconciler.validatePackagingBalance(
                new BigDecimal("500.000"),
                new BigDecimal("494.000"),
                new BigDecimal("4.000"),
                new BigDecimal("2.000")
        );
        assertThat(ok.damagedQty()).isEqualByComparingTo("2.000");

        assertThatThrownBy(() -> PackingReconciler.validatePackagingBalance(
                new BigDecimal("500.000"),
                new BigDecimal("490.000"),
                new BigDecimal("4.000"),
                new BigDecimal("2.000")
        )).isInstanceOf(DomainException.BusinessRuleViolationException.class);
    }
}
