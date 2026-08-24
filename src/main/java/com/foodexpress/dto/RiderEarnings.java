package com.foodexpress.dto;

import java.math.BigDecimal;

import com.foodexpress.util.MoneyUtil;

/**
 * A rider's demo earnings and delivery record.
 *
 * @param lifetimeEarnings   running balance, including the history seeded at startup
 * @param earnedThisSession  earned from deliveries completed during this run
 * @param averagePerDelivery mean earning across this run's completed deliveries
 * @param lifetimeDeliveries total completed deliveries on the account
 * @param deliveriesThisSession deliveries completed during this run
 * @param activeDeliveries   assignments in progress right now
 * @param averageMinutes     mean minutes from accepting to delivering
 * @param rating             mean rider review score, or 0 when unrated
 * @param ratingCount        how many rider reviews exist
 */
public record RiderEarnings(
        BigDecimal lifetimeEarnings,
        BigDecimal earnedThisSession,
        BigDecimal averagePerDelivery,
        int lifetimeDeliveries,
        int deliveriesThisSession,
        int activeDeliveries,
        int averageMinutes,
        double rating,
        int ratingCount) {

    public static RiderEarnings empty() {
        return new RiderEarnings(MoneyUtil.ZERO, MoneyUtil.ZERO, MoneyUtil.ZERO,
                0, 0, 0, 0, 0.0, 0);
    }

    public boolean hasActiveDelivery() {
        return activeDeliveries > 0;
    }
}
