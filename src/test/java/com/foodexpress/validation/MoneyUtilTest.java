package com.foodexpress.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("MoneyUtil - BigDecimal money arithmetic")
class MoneyUtilTest {

    @Test
    @DisplayName("every produced amount carries the two-decimal money scale")
    void normalisesScale() {
        assertEquals(2, MoneyUtil.of("120").scale());
        assertEquals(2, MoneyUtil.of(450L).scale());
        assertEquals(2, MoneyUtil.normalize(new BigDecimal("12.3456")).scale());
        assertEquals(2, MoneyUtil.ZERO.scale());
    }

    @Test
    @DisplayName("rounding is HALF_UP at two decimal places")
    void roundsHalfUp() {
        assertEquals(new BigDecimal("12.35"), MoneyUtil.normalize(new BigDecimal("12.345")));
        assertEquals(new BigDecimal("12.34"), MoneyUtil.normalize(new BigDecimal("12.344")));
    }

    @Test
    @DisplayName("add, subtract and multiply keep the money scale")
    void arithmetic() {
        assertEquals(MoneyUtil.of("370.50"),
                MoneyUtil.add(MoneyUtil.of("250.00"), MoneyUtil.of("120.50")));
        assertEquals(MoneyUtil.of("129.50"),
                MoneyUtil.subtract(MoneyUtil.of("250.00"), MoneyUtil.of("120.50")));
        assertEquals(MoneyUtil.of("750.00"),
                MoneyUtil.multiply(MoneyUtil.of("250.00"), 3));
    }

    @Test
    @DisplayName("null amounts are treated as zero rather than throwing")
    void nullSafety() {
        assertEquals(MoneyUtil.ZERO, MoneyUtil.normalize(null));
        assertEquals(MoneyUtil.of("50.00"), MoneyUtil.add(null, MoneyUtil.of("50.00")));
        assertEquals(MoneyUtil.ZERO, MoneyUtil.multiply(null, 4));
    }

    @Test
    @DisplayName("percentOf computes a percentage discount")
    void percentages() {
        assertEquals(MoneyUtil.of("200.00"), MoneyUtil.percentOf(MoneyUtil.of("1000.00"), 20));
        assertEquals(MoneyUtil.of("32.50"), MoneyUtil.percentOf(MoneyUtil.of("650.00"), 5));
    }

    @Test
    @DisplayName("min and max support discount caps")
    void minMax() {
        assertEquals(MoneyUtil.of("150.00"),
                MoneyUtil.min(MoneyUtil.of("240.00"), MoneyUtil.of("150.00")));
        assertEquals(MoneyUtil.of("240.00"),
                MoneyUtil.max(MoneyUtil.of("240.00"), MoneyUtil.of("150.00")));
    }

    @Test
    @DisplayName("a total can never fall below zero")
    void clampsAtZero() {
        assertEquals(MoneyUtil.ZERO, MoneyUtil.atLeastZero(MoneyUtil.of("-45.00")));
        assertEquals(MoneyUtil.of("45.00"), MoneyUtil.atLeastZero(MoneyUtil.of("45.00")));
    }

    @Test
    @DisplayName("sign helpers behave regardless of scale")
    void signHelpers() {
        assertTrue(MoneyUtil.isZero(new BigDecimal("0.000")));
        assertTrue(MoneyUtil.isPositive(MoneyUtil.of("0.01")));
        assertTrue(MoneyUtil.isNegative(MoneyUtil.of("-0.01")));
        assertFalse(MoneyUtil.isPositive(MoneyUtil.ZERO));
        assertTrue(MoneyUtil.atLeast(MoneyUtil.of("500.00"), MoneyUtil.of("500.00")));
        assertFalse(MoneyUtil.atLeast(MoneyUtil.of("499.99"), MoneyUtil.of("500.00")));
    }

    @Test
    @DisplayName("formatting produces the BDT presentation used across the UI")
    void formatting() {
        assertEquals("BDT 1,250.00", MoneyUtil.format(MoneyUtil.of("1250")));
        assertEquals("99.50", MoneyUtil.formatPlain(MoneyUtil.of("99.5")));
    }
}
