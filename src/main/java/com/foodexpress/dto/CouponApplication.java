package com.foodexpress.dto;

import java.math.BigDecimal;

import com.foodexpress.model.Coupon;
import com.foodexpress.util.MoneyUtil;

/**
 * The outcome of trying to apply a coupon to a subtotal.
 *
 * <p>A rejected coupon is a normal outcome, not an error, so this carries the reason rather
 * than throwing: the checkout screen shows the message beside the coupon field.</p>
 *
 * @param accepted        whether the coupon applies
 * @param coupon          the coupon that was looked up, or {@code null} when unknown
 * @param discount        the discount to subtract, already capped; zero when rejected
 * @param freeDelivery    whether the delivery fee should be waived
 * @param message         what to show the customer, accepted or not
 */
public record CouponApplication(
        boolean accepted,
        Coupon coupon,
        BigDecimal discount,
        boolean freeDelivery,
        String message) {

    /** No coupon was entered. */
    public static CouponApplication none() {
        return new CouponApplication(false, null, MoneyUtil.ZERO, false, null);
    }

    /** The coupon does not apply, with the reason to show the customer. */
    public static CouponApplication rejected(Coupon coupon, String reason) {
        return new CouponApplication(false, coupon, MoneyUtil.ZERO, false, reason);
    }

    /** The coupon reduces the subtotal by a fixed or percentage amount. */
    public static CouponApplication discounting(Coupon coupon, BigDecimal discount,
                                                String message) {
        return new CouponApplication(true, coupon, MoneyUtil.normalize(discount), false, message);
    }

    /** The coupon waives the delivery fee. */
    public static CouponApplication freeingDelivery(Coupon coupon, String message) {
        return new CouponApplication(true, coupon, MoneyUtil.ZERO, true, message);
    }

    public String code() {
        return coupon == null ? null : coupon.getCode();
    }
}
