package com.foodexpress.dto;

import java.math.BigDecimal;
import java.util.List;

import com.foodexpress.util.MoneyUtil;

/**
 * A restaurant's sales figures, computed by {@code AnalyticsService}.
 *
 * @param completedOrders orders that reached DELIVERED
 * @param activeOrders    orders still in progress
 * @param cancelledOrders orders that were cancelled or rejected
 * @param grossRevenue    total charged across delivered orders
 * @param netFoodRevenue  the food component only, excluding fees and after discounts
 * @param discountsGiven  total discount granted through coupons
 * @param averageOrderValue gross revenue divided by completed orders
 * @param topItems        best sellers, most ordered first
 * @param averageRating   mean restaurant review score, or 0 when unrated
 * @param reviewCount     how many restaurant reviews exist
 */
public record SalesSummary(
        int completedOrders,
        int activeOrders,
        int cancelledOrders,
        BigDecimal grossRevenue,
        BigDecimal netFoodRevenue,
        BigDecimal discountsGiven,
        BigDecimal averageOrderValue,
        List<TopItem> topItems,
        double averageRating,
        int reviewCount) {

    /** One best-selling dish. */
    public record TopItem(String name, int quantity, BigDecimal revenue) {
    }

    public static SalesSummary empty() {
        return new SalesSummary(0, 0, 0, MoneyUtil.ZERO, MoneyUtil.ZERO, MoneyUtil.ZERO,
                MoneyUtil.ZERO, List.of(), 0.0, 0);
    }

    public int totalOrders() {
        return completedOrders + activeOrders + cancelledOrders;
    }

    /** Share of orders that were delivered rather than cancelled or rejected. */
    public double completionRate() {
        int finished = completedOrders + cancelledOrders;
        return finished == 0 ? 0.0 : (double) completedOrders / finished;
    }
}
