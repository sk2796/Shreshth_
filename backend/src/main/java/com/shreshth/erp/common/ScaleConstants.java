package com.shreshth.erp.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Standardized numeric precision and rounding rules for the ERP.
 * All weights use scale 3; all monetary values use scale 2. Double/float are never used.
 */
public final class ScaleConstants {

    public static final int WEIGHT_SCALE = 3;
    public static final int MONEY_SCALE = 2;
    public static final int PERCENT_SCALE = 3;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private ScaleConstants() {
    }

    public static BigDecimal weight(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(WEIGHT_SCALE, ROUNDING_MODE);
    }

    public static BigDecimal money(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(MONEY_SCALE, ROUNDING_MODE);
    }

    public static BigDecimal percent(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(PERCENT_SCALE, ROUNDING_MODE);
    }
}
