package com.foodexpress.dto;

import java.math.BigDecimal;

import com.foodexpress.util.MoneyUtil;

/**
 * The money breakdown of a cart or an order.
 *
 * <p>Produced only by {@code CartService}. Screens display these figures and never compute
 * their own, which is what enforces the rule that a total supplied by a controller is never
 * trusted.</p>
 *
 * @param subtotal        sum of every line total
 * @param discount        coupon discount actually applied, already capped
 * @param deliveryFee     the restaurant's fee, or zero when a free-delivery coupon applies
 * @param serviceFee      platform fee
 * @param grandTotal      what the customer pays
 * @param appliedCouponCode the coupon that produced the discount, or {@code null}
 * @param couponMessage   what to tell the customer about the coupon, or {@code null}
 * @param itemCount       number of individual units in the cart
 */
public record CartTotals(
        BigDecimal subtotal,
        BigDecimal discount,
        BigDecimal deliveryFee,
        BigDecimal serviceFee,
        BigDecimal grandTotal,
        String appliedCouponCode,
        String couponMessage,
        int itemCount) {

    /** The totals of an empty cart. */
    public static CartTotals empty() {
        return new CartTotals(MoneyUtil.ZERO, MoneyUtil.ZERO, MoneyUtil.ZERO, MoneyUtil.ZERO,
                MoneyUtil.ZERO, null, null, 0);
    }

    public boolean isEmpty() {
        return itemCount == 0;
    }

    public boolean hasDiscount() {
        return MoneyUtil.isPositive(discount);
    }

    public boolean hasCoupon() {
        return appliedCouponCode != null && !appliedCouponCode.isBlank();
    }

    /** True when a free-delivery coupon zeroed the fee. */
    public boolean isDeliveryFree() {
        return MoneyUtil.isZero(deliveryFee);
    }

    /** Total saving shown to the customer: the discount plus any waived delivery fee. */
    public BigDecimal totalSaving() {
        return discount;
    }
}
