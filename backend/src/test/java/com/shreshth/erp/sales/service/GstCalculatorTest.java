package com.shreshth.erp.sales.service;

import com.shreshth.erp.masters.entity.TaxRate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class GstCalculatorTest {

    private TaxRate gst5() {
        TaxRate tr = new TaxRate();
        tr.setCode("GST5");
        tr.setName("GST 5%");
        tr.setHsnCode("1101");
        tr.setCgstPercent(new BigDecimal("2.500"));
        tr.setSgstPercent(new BigDecimal("2.500"));
        tr.setIgstPercent(new BigDecimal("5.000"));
        return tr;
    }

    @Test
    void computesIntraStateCgstAndSgstWithDiscount() {
        assertThat(GstCalculator.isInterState("23", "23")).isFalse();
        var res = GstCalculator.computeLine(100, new BigDecimal("50.00"), new BigDecimal("10.000"), gst5(), false);

        assertThat(res.grossAmount()).isEqualByComparingTo("5000.00");
        assertThat(res.discountAmount()).isEqualByComparingTo("500.00");
        assertThat(res.taxableAmount()).isEqualByComparingTo("4500.00");
        assertThat(res.cgstAmount()).isEqualByComparingTo("112.50");
        assertThat(res.sgstAmount()).isEqualByComparingTo("112.50");
        assertThat(res.igstAmount()).isEqualByComparingTo("0.00");
        assertThat(res.lineTotal()).isEqualByComparingTo("4725.00");
    }

    @Test
    void computesInterStateIgst() {
        assertThat(GstCalculator.isInterState("23", "27")).isTrue();
        var res = GstCalculator.computeLine(50, new BigDecimal("40.00"), BigDecimal.ZERO, gst5(), true);

        assertThat(res.taxableAmount()).isEqualByComparingTo("2000.00");
        assertThat(res.cgstAmount()).isEqualByComparingTo("0.00");
        assertThat(res.sgstAmount()).isEqualByComparingTo("0.00");
        assertThat(res.igstAmount()).isEqualByComparingTo("100.00");
        assertThat(res.lineTotal()).isEqualByComparingTo("2100.00");
    }
}
