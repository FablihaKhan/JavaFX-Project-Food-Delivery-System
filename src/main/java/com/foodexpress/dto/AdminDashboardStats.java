package com.foodexpress.dto;

import java.math.BigDecimal;
import java.util.Map;

import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.util.MoneyUtil;

/**
 * The platform-wide figures shown on the admin dashboard.
 *
 * @param totalUsers         every account, whatever the role
 * @param customers          customer accounts
 * @param blockedUsers       accounts an administrator has blocked
 * @param restaurants        approved restaurants
 * @param pendingRestaurants restaurants awaiting a decision
 * @param riders             approved riders
 * @param onlineRiders       riders who are approved and currently online
 * @param pendingRiders      riders awaiting approval
 * @param totalOrders        every order ever placed this run
 * @param activeOrders       orders still moving towards delivery
 * @param deliveredOrders    orders that arrived
 * @param ordersByStatus     count of orders in each status
 * @param grossRevenue       total charged across delivered orders
 * @param averageOrderValue  gross revenue divided by delivered orders
 * @param openComplaints     complaints still to be handled
 */
public record AdminDashboardStats(
        int totalUsers,
        int customers,
        int blockedUsers,
        int restaurants,
        int pendingRestaurants,
        int riders,
        int onlineRiders,
        int pendingRiders,
        int totalOrders,
        int activeOrders,
        int deliveredOrders,
        Map<OrderStatus, Integer> ordersByStatus,
        BigDecimal grossRevenue,
        BigDecimal averageOrderValue,
        int openComplaints) {

    public static AdminDashboardStats empty() {
        return new AdminDashboardStats(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, Map.of(),
                MoneyUtil.ZERO, MoneyUtil.ZERO, 0);
    }

    public int countOf(OrderStatus status) {
        return ordersByStatus.getOrDefault(status, 0);
    }

    /** Orders the admin still has to find a rider for. */
    public int awaitingRider() {
        return countOf(OrderStatus.READY_FOR_PICKUP);
    }
}
