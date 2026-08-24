package com.foodexpress.controller.admin;

import java.util.List;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.dto.AdminDashboardStats;
import com.foodexpress.dto.RiderEarnings;
import com.foodexpress.model.Rider;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.service.AdminService;
import com.foodexpress.service.AnalyticsService;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Platform-wide figures: revenue per restaurant, order outcomes and rider performance.
 *
 * <p>All of it is derived from the live orders each time the screen opens.</p>
 */
public class AdminAnalyticsController {

    private final AdminService adminService;
    private final AnalyticsService analyticsService;

    @FXML private FlowPane statsPane;
    @FXML private VBox revenueBox;
    @FXML private VBox statusBox;
    @FXML private VBox ridersBox;

    public AdminAnalyticsController(AdminService adminService,
                                    AnalyticsService analyticsService) {
        this.adminService = adminService;
        this.analyticsService = analyticsService;
    }

    @FXML
    private void initialize() {
        AdminDashboardStats stats = analyticsService.platformStats();

        renderStats(stats);
        renderRevenue();
        renderStatuses(stats);
        renderRiders();
    }

    private void renderStats(AdminDashboardStats stats) {
        int completed = stats.deliveredOrders();
        int cancelled = stats.countOf(OrderStatus.CANCELLED)
                + stats.countOf(OrderStatus.REJECTED);
        double completionRate = completed + cancelled == 0
                ? 0 : (double) completed / (completed + cancelled);

        statsPane.getChildren().setAll(
                UiFactory.statTile("Gross revenue", MoneyUtil.format(stats.grossRevenue()),
                        "Across every restaurant", "stat-tile-accent-green"),
                UiFactory.statTile("Average order", MoneyUtil.format(stats.averageOrderValue()),
                        "Per delivered order", "stat-tile-accent-blue"),
                UiFactory.statTile("Delivered", String.valueOf(completed),
                        "Completed orders", "stat-tile-accent-brand"),
                UiFactory.statTile("Completion rate",
                        String.format("%.0f%%", completionRate * 100),
                        "Delivered vs cancelled", "stat-tile-accent-amber"),
                UiFactory.statTile("Active orders", String.valueOf(stats.activeOrders()),
                        "In progress right now", null),
                UiFactory.statTile("Blocked accounts", String.valueOf(stats.blockedUsers()),
                        "Of " + stats.totalUsers() + " accounts", null));
    }

    private void renderRevenue() {
        List<AnalyticsService.RestaurantRevenue> rows = analyticsService.revenueByRestaurant();
        revenueBox.getChildren().clear();

        if (rows.isEmpty()) {
            revenueBox.getChildren().add(UiFactory.emptyState("📈", "No revenue yet",
                    "Revenue appears once orders have been delivered."));
            return;
        }

        java.math.BigDecimal best = rows.get(0).revenue();

        for (AnalyticsService.RestaurantRevenue row : rows) {
            VBox block = new VBox(5);

            HBox header = new HBox(9);
            header.setAlignment(Pos.CENTER_LEFT);

            Label name = new Label(row.restaurant().getName());
            name.getStyleClass().add("h4");

            Label meta = new Label(row.completedOrders() + " delivered  ·  "
                    + (row.averageRating() == 0 ? "no rating"
                    : String.format("%.1f ★", row.averageRating())));
            meta.getStyleClass().add("faint-text");

            Label figure = new Label(MoneyUtil.format(row.revenue()));
            figure.getStyleClass().add("money-text");

            header.getChildren().addAll(name, meta, UiFactory.spacer(), figure);

            StackPane track = new StackPane();
            track.getStyleClass().add("bar-track");
            track.setAlignment(Pos.CENTER_LEFT);

            StackPane fill = new StackPane();
            fill.getStyleClass().add("bar-fill");
            double share = MoneyUtil.isPositive(best)
                    ? row.revenue().doubleValue() / best.doubleValue() : 0;
            fill.setMaxWidth(Math.max(0.02, share) * 700);
            track.getChildren().add(fill);

            block.getChildren().addAll(header, track);
            revenueBox.getChildren().add(block);
        }
    }

    private void renderStatuses(AdminDashboardStats stats) {
        statusBox.getChildren().clear();

        for (OrderStatus status : OrderStatus.values()) {
            int count = stats.countOf(status);
            if (count == 0) {
                continue;
            }
            HBox row = new HBox(9);
            row.setAlignment(Pos.CENTER_LEFT);

            Label badge = UiFactory.badge(status.getLabel().toUpperCase(),
                    status.badgeStyleClass());
            badge.setMinWidth(150);

            Label value = new Label(String.valueOf(count));
            value.getStyleClass().add("h4");

            row.getChildren().addAll(badge, UiFactory.spacer(), value);
            statusBox.getChildren().add(row);
        }
    }

    private void renderRiders() {
        List<Rider> riders = adminService.allRiders();
        ridersBox.getChildren().clear();

        if (riders.isEmpty()) {
            ridersBox.getChildren().add(UiFactory.emptyState("🛵", "No riders",
                    "Rider performance appears here once riders join the platform."));
            return;
        }

        for (Rider rider : riders) {
            RiderEarnings earnings = analyticsService.earningsFor(rider.getId());

            VBox block = new VBox(3);

            HBox header = new HBox(9);
            header.setAlignment(Pos.CENTER_LEFT);

            Label name = new Label(rider.getFullName());
            name.getStyleClass().add("h4");

            header.getChildren().addAll(name,
                    UiFactory.badge(rider.isAvailableForAssignment() ? "ONLINE" : "OFFLINE",
                            rider.isAvailableForAssignment() ? "badge-success" : "badge-neutral"),
                    UiFactory.spacer(),
                    new Label(MoneyUtil.format(earnings.lifetimeEarnings())));

            Label meta = new Label(earnings.lifetimeDeliveries() + " deliveries  ·  "
                    + (earnings.ratingCount() == 0 ? "no rating"
                    : String.format("%.1f ★", earnings.rating()))
                    + (earnings.averageMinutes() == 0 ? ""
                    : "  ·  " + DateTimeUtil.minutesLabel(earnings.averageMinutes())
                    + " average"));
            meta.getStyleClass().add("faint-text");

            block.getChildren().addAll(header, meta);
            ridersBox.getChildren().add(block);
        }
    }
}
