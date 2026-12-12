package com.shreshth.erp.production;

import com.shreshth.erp.common.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MassBalanceCalculatorTest {

    private static final BigDecimal MIN_YIELD = new BigDecimal("96.000");
    private static final BigDecimal MAX_YIELD = new BigDecimal("98.000");

    @Test
    void computesWastageAndYieldWithinExpectedRangeWithoutAlert() {
        MassBalanceCalculator.Result res = MassBalanceCalculator.calculate(
                new BigDecimal("500.000"),
                new BigDecimal("485.000"),
                new BigDecimal("10.000"),
                MIN_YIELD,
                MAX_YIELD
        );

        assertThat(res.wastageKg()).isEqualByComparingTo("5.000");
        assertThat(res.wastageKg().scale()).isEqualTo(3);
        assertThat(res.yieldPercent()).isEqualByComparingTo("97.000");
        assertThat(res.yieldPercent().scale()).isEqualTo(3);
        assertThat(res.yieldAlert()).isFalse();
    }

    @Test
    void raisesYieldAlertWhenOutsideExpectedRange() {
        MassBalanceCalculator.Result low = MassBalanceCalculator.calculate(
                new BigDecimal("100.000"),
                new BigDecimal("94.000"),
                new BigDecimal("2.000"),
                MIN_YIELD,
                MAX_YIELD
        );
        assertThat(low.wastageKg()).isEqualByComparingTo("4.000");
        assertThat(low.yieldPercent()).isEqualByComparingTo("94.000");
        assertThat(low.yieldAlert()).isTrue();

        MassBalanceCalculator.Result high = MassBalanceCalculator.calculate(
                new BigDecimal("100.000"),
                new BigDecimal("99.000"),
                BigDecimal.ZERO,
                MIN_YIELD,
                MAX_YIELD
        );
        assertThat(high.wastageKg()).isEqualByComparingTo("1.000");
        assertThat(high.yieldAlert()).isTrue();
    }

    @Test
    void rejectsBatchWhereOutputExceedsInput() {
        assertThatThrownBy(() -> MassBalanceCalculator.calculate(
                new BigDecimal("50.000"),
                new BigDecimal("49.000"),
                new BigDecimal("2.000"),
                MIN_YIELD,
                MAX_YIELD
        )).isInstanceOf(DomainException.BusinessRuleViolationException.class)
                .hasMessageContaining("cannot exceed input");
    }
}
