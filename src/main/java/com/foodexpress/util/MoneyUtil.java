package com.foodexpress.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Central money arithmetic for FoodExpress.
 *
 * <p>Every monetary value in the application is a {@link BigDecimal} scaled to two decimal
 * places with {@link RoundingMode#HALF_UP}. {@code float} and {@code double} are never used
 * for money anywhere in the code base.</p>
 */
public final class MoneyUtil {

    /** Scale used by every monetary value. */
    public static final int SCALE = 2;

    /** Rounding policy used by every monetary calculation. */
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    /** Zero, already normalised to the money scale. */
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, ROUNDING);

    private MoneyUtil() {
    }

    /** Builds a money value from a decimal literal, e.g. {@code of("249.50")}. */
    public static BigDecimal of(String amount) {
        return normalize(new BigDecimal(amount));
    }

    /** Builds a money value from a whole number of taka. */
    public static BigDecimal of(long amount) {
        return normalize(BigDecimal.valueOf(amount));
    }

    /** Applies the standard scale and rounding; {@code null} becomes zero. */
    public static BigDecimal normalize(BigDecimal amount) {
        return amount == null ? ZERO : amount.setScale(SCALE, ROUNDING);
    }

    public static BigDecimal add(BigDecimal a, BigDecimal b) {
        return normalize(nullToZero(a).add(nullToZero(b)));
    }

    public static BigDecimal subtract(BigDecimal a, BigDecimal b) {
        return normalize(nullToZero(a).subtract(nullToZero(b)));
    }

    /** Multiplies a unit price by an item quantity. */
    public static BigDecimal multiply(BigDecimal unitPrice, int quantity) {
        return normalize(nullToZero(unitPrice).multiply(BigDecimal.valueOf(quantity)));
    }

    /** Returns {@code percent}% of {@code amount}, e.g. {@code percentOf(base, 20)}. */
    public static BigDecimal percentOf(BigDecimal amount, int percent) {
        return normalize(nullToZero(amount)
                .multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), SCALE + 2, ROUNDING));
    }

    /** Returns the smaller of two amounts, used for discount caps. */
    public static BigDecimal min(BigDecimal a, BigDecimal b) {
        return nullToZero(a).compareTo(nullToZero(b)) <= 0 ? normalize(a) : normalize(b);
    }

    /** Returns the larger of two amounts. */
    public static BigDecimal max(BigDecimal a, BigDecimal b) {
        return nullToZero(a).compareTo(nullToZero(b)) >= 0 ? normalize(a) : normalize(b);
    }

    /** Clamps a negative result to zero; a total can never be below zero. */
    public static BigDecimal atLeastZero(BigDecimal amount) {
        return max(amount, ZERO);
    }

    public static boolean isZero(BigDecimal amount) {
        return nullToZero(amount).compareTo(BigDecimal.ZERO) == 0;
    }

    public static boolean isPositive(BigDecimal amount) {
        return nullToZero(amount).compareTo(BigDecimal.ZERO) > 0;
    }

    public static boolean isNegative(BigDecimal amount) {
        return nullToZero(amount).compareTo(BigDecimal.ZERO) < 0;
    }

    /** Returns {@code true} when {@code amount >= threshold}. */
    public static boolean atLeast(BigDecimal amount, BigDecimal threshold) {
        return nullToZero(amount).compareTo(nullToZero(threshold)) >= 0;
    }

    /** Formats an amount for display, e.g. {@code "BDT 1,250.00"}. */
    public static String format(BigDecimal amount) {
        return "BDT " + formatPlain(amount);
    }

    /** Formats an amount without the currency prefix, e.g. {@code "1,250.00"}. */
    public static String formatPlain(BigDecimal amount) {
        return String.format("%,.2f", normalize(amount));
    }

    private static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
