package com.expensemanager.api;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * BigDecimal money calculation helpers ensuring exact decimal precision.
 */
public final class MoneyUtil {
    private MoneyUtil() {
    }

    public static BigDecimal of(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal pct(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return part.multiply(BigDecimal.valueOf(100))
                .divide(total, 1, RoundingMode.HALF_UP);
    }
}
