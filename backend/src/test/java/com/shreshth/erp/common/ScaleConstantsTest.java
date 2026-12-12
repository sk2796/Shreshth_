package com.shreshth.erp.common;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ScaleConstantsTest {

    @Test
    void enforcesWeightScale3AndMoneyScale2() {
        BigDecimal weight = ScaleConstants.weight(new BigDecimal("49.1235"));
        BigDecimal money = ScaleConstants.money(new BigDecimal("195.555"));
        BigDecimal pct = ScaleConstants.percent(new BigDecimal("96.4567"));

        assertThat(weight).isEqualByComparingTo("49.124");
        assertThat(weight.scale()).isEqualTo(3);

        assertThat(money).isEqualByComparingTo("195.56");
        assertThat(money.scale()).isEqualTo(2);

        assertThat(pct).isEqualByComparingTo("96.457");
        assertThat(pct.scale()).isEqualTo(3);

        assertThat(ScaleConstants.weight(null)).isNull();
        assertThat(ScaleConstants.money(null)).isNull();
    }
}
