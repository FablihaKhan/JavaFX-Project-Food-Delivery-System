package com.foodexpress.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.foodexpress.dto.AdminDashboardStats;
import com.foodexpress.dto.RiderEarnings;
import com.foodexpress.dto.SalesSummary;
import com.foodexpress.model.Complaint;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Review;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.RestaurantApprovalStatus;
import com.foodexpress.model.enums.RiderApprovalStatus;
import com.foodexpress.model.enums.Role;
import com.foodexpress.repository.OrderRepository;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.repository.ReviewRepository;
import com.foodexpress.repository.RiderRepository;
import com.foodexpress.repository.UserRepository;
import com.foodexpress.data.DemoDataStore;
import com.foodexpress.util.MoneyUtil;

/**
 * Derives every figure shown on a dashboard from the live order data.
 *
 * <p>Nothing is cached or pre-aggregated: each call recomputes from the current repositories,
 * so an order placed a second ago is already reflected in the admin's and the restaurant's
 * numbers.</p>
 */
public class AnalyticsService {

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final UserRepository users;
    private final RiderRepository riders;
    private final ReviewRepository reviews;
    private final DemoDataStore store;

    public AnalyticsService(OrderRepository orders, RestaurantRepository restaurants,
                            UserRepository users, RiderRepository riders,
                            ReviewRepository reviews, DemoDataStore store) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.users = users;
        this.riders = riders;
        this.reviews = reviews;
        this.store = store;
    }

    // =========================================================================
    // Restaurant
    // =========================================================================

    /** The sales summary for one restaurant. */
    public SalesSummary salesFor(long restaurantId) {
        List<Order> restaurantOrders = orders.findByRestaurantId(restaurantId);
        if (restaurantOrders.isEmpty()) {
            return SalesSummary.empty();
        }

        int completed = 0;
        int active = 0;
        int cancelled = 0;
        BigDecimal gross = MoneyUtil.ZERO;
        BigDecimal netFood = MoneyUtil.ZERO;
        BigDecimal discounts = MoneyUtil.ZERO;

        // Best sellers count only orders that actually completed.
        Map<String, int[]> quantityByItem = new LinkedHashMap<>();
        Map<String, BigDecimal> revenueByItem = new LinkedHashMap<>();

        for (Order order : restaurantOrders) {
            switch (order.getStatus()) {
                case DELIVERED -> {
                    completed++;
                    gross = MoneyUtil.add(gross, order.getGrandTotal());
                    netFood = MoneyUtil.add(netFood,
                            MoneyUtil.subtract(order.getSubtotal(), order.getDiscount()));
                    discounts = MoneyUtil.add(discounts, order.getDiscount());

                    for (OrderItem item : order.getItems()) {
                        quantityByItem.computeIfAbsent(item.getItemName(), key -> new int[1])[0]
                                += item.getQuantity();
                        revenueByItem.merge(item.getItemName(), item.getLineTotal(),
                                MoneyUtil::add);
                    }
                }
                case CANCELLED, REJECTED -> cancelled++;
                default -> active++;
            }
        }

        List<SalesSummary.TopItem> topItems = new ArrayList<>();
        quantityByItem.forEach((name, quantity) -> topItems.add(new SalesSummary.TopItem(
                name, quantity[0], revenueByItem.getOrDefault(name, MoneyUtil.ZERO))));
        topItems.sort(Comparator.comparingInt(SalesSummary.TopItem::quantity).reversed());

        BigDecimal averageOrderValue = completed == 0
                ? MoneyUtil.ZERO
                : MoneyUtil.normalize(gross.divide(BigDecimal.valueOf(completed),
                MoneyUtil.SCALE + 2, MoneyUtil.ROUNDING));

        List<Review> restaurantReviews = reviews.findByRestaurantId(restaurantId);
        double averageRating = restaurantReviews.isEmpty() ? 0.0
                : Math.round(restaurantReviews.stream()
                .mapToInt(Review::getRating).average().orElse(0.0) * 10.0) / 10.0;

        return new SalesSummary(completed, active, cancelled, gross, netFood, discounts,
                averageOrderValue, List.copyOf(topItems), averageRating,
                restaurantReviews.size());
    }

    // =========================================================================
    // Rider
    // =========================================================================

    /** Earnings and delivery counts for one rider. */
    public RiderEarnings earningsFor(long riderId) {
        List<DeliveryAssignment> completed = riders.findCompletedAssignmentsByRiderId(riderId);
        Rider rider = riders.findById(riderId).orElse(null);

        BigDecimal fromAssignments = MoneyUtil.ZERO;
        long totalMinutes = 0;
        int timedDeliveries = 0;

        for (DeliveryAssignment assignment : completed) {
            fromAssignments = MoneyUtil.add(fromAssignments, assignment.getEarning());
            long minutes = assignment.getDeliveryMinutes();
            if (minutes >= 0) {
                totalMinutes += minutes;
                timedDeliveries++;
            }
        }

        // The rider's running balance also carries the demo history seeded at startup.
        BigDecimal lifetime = rider == null ? fromAssignments : rider.getTotalEarnings();
        int lifetimeDeliveries = rider == null ? completed.size()
                : Math.max(rider.getCompletedDeliveries(), completed.size());

        BigDecimal averagePerDelivery = completed.isEmpty()
                ? MoneyUtil.ZERO
                : MoneyUtil.normalize(fromAssignments.divide(
                BigDecimal.valueOf(completed.size()), MoneyUtil.SCALE + 2, MoneyUtil.ROUNDING));

        int averageMinutes = timedDeliveries == 0 ? 0 : (int) (totalMinutes / timedDeliveries);

        List<DeliveryAssignment> active = riders.findAssignmentsByRiderId(riderId).stream()
                .filter(assignment -> !assignment.isCompleted())
                .toList();

        return new RiderEarnings(lifetime, fromAssignments, averagePerDelivery,
                lifetimeDeliveries, completed.size(), active.size(), averageMinutes,
                rider == null ? 0.0 : rider.getRating(),
                rider == null ? 0 : rider.getRatingCount());
    }

    // =========================================================================
    // Admin
    // =========================================================================

    /** The platform-wide figures for the admin dashboard. */
    public AdminDashboardStats platformStats() {
        List<User> allUsers = users.findAll();
        List<Order> allOrders = orders.findAll();
        List<Restaurant> allRestaurants = restaurants.findAll();
        List<Rider> allRiders = riders.findAll();

        Map<OrderStatus, Integer> byStatus = new EnumMap<>(OrderStatus.class);
        BigDecimal gross = MoneyUtil.ZERO;
        int delivered = 0;
        int active = 0;

        for (Order order : allOrders) {
            byStatus.merge(order.getStatus(), 1, Integer::sum);
            if (order.getStatus() == OrderStatus.DELIVERED) {
                delivered++;
                gross = MoneyUtil.add(gross, order.getGrandTotal());
            } else if (order.getStatus().isActive()) {
                active++;
            }
        }

        BigDecimal averageOrderValue = delivered == 0
                ? MoneyUtil.ZERO
                : MoneyUtil.normalize(gross.divide(BigDecimal.valueOf(delivered),
                MoneyUtil.SCALE + 2, MoneyUtil.ROUNDING));

        int openComplaints = (int) store.complaints().values().stream()
                .filter(Complaint::isOpen).count();

        return new AdminDashboardStats(
                allUsers.size(),
                (int) allUsers.stream().filter(user -> user.getRole() == Role.CUSTOMER).count(),
                (int) allUsers.stream().filter(User::isBlocked).count(),
                (int) allRestaurants.stream().filter(Restaurant::isApproved).count(),
                (int) allRestaurants.stream().filter(restaurant ->
                        restaurant.getApprovalStatus() == RestaurantApprovalStatus.PENDING).count(),
                (int) allRiders.stream().filter(rider ->
                        rider.getApprovalStatus() == RiderApprovalStatus.APPROVED).count(),
                (int) allRiders.stream().filter(Rider::isAvailableForAssignment).count(),
                (int) allRiders.stream().filter(rider ->
                        rider.getApprovalStatus() == RiderApprovalStatus.PENDING).count(),
                allOrders.size(),
                active,
                delivered,
                Map.copyOf(byStatus),
                gross,
                averageOrderValue,
                openComplaints);
    }

    /** Revenue per restaurant, highest first, for the admin's analytics screen. */
    public List<RestaurantRevenue> revenueByRestaurant() {
        List<RestaurantRevenue> rows = new ArrayList<>();
        for (Restaurant restaurant : restaurants.findAll()) {
            SalesSummary summary = salesFor(restaurant.getId());
            rows.add(new RestaurantRevenue(restaurant, summary.completedOrders(),
                    summary.grossRevenue(), summary.averageRating()));
        }
        rows.sort(Comparator.comparing(RestaurantRevenue::revenue).reversed());
        return List.copyOf(rows);
    }

    /** One row of the admin's revenue table. */
    public record RestaurantRevenue(Restaurant restaurant, int completedOrders,
                                    BigDecimal revenue, double averageRating) {
    }
}
