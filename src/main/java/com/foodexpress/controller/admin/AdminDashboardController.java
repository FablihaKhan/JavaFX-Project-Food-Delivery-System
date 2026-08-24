package com.foodexpress.controller.admin;

import java.util.List;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.dto.AdminDashboardStats;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.service.AdminService;
import com.foodexpress.service.AnalyticsService;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The platform at a glance, plus the demo-data reset.
 *
 * <p>Every figure is recomputed by {@link AnalyticsService} when the screen opens, so an order
 * placed seconds ago on the customer screen is already counted here.</p>
 */
public class AdminDashboardController {

    private final AdminService adminService;
    private final AnalyticsService analyticsService;
    private final ContentRouter router;

    @FXML private FlowPane statsPane;
    @FXML private Label actionCount;
    @FXML private VBox actionsBox;
    @FXML private VBox statusBox;
    @FXML private VBox revenueBox;
    @FXML private Button resetButton;

    public AdminDashboardController(AdminService adminService, AnalyticsService analyticsService,
                                    ContentRouter router) {
        this.adminService = adminService;
        this.analyticsService = analyticsService;
        this.router = router;
    }

    @FXML
    private void initialize() {
        resetButton.setOnAction(event -> onResetDemoData());
        render();
    }

    private void render() {
        AdminDashboardStats stats = analyticsService.platformStats();

        renderStats(stats);
        renderActions(stats);
        renderStatusBreakdown(stats);
        renderRevenue();
    }

    private void renderStats(AdminDashboardStats stats) {
        statsPane.getChildren().setAll(
                UiFactory.statTile("Orders today", String.valueOf(stats.totalOrders()),
                        stats.activeOrders() + " still in progress", "stat-tile-accent-brand"),
                UiFactory.statTile("Gross revenue", MoneyUtil.format(stats.grossRevenue()),
                        "From " + stats.deliveredOrders() + " delivered orders",
                        "stat-tile-accent-green"),
                UiFactory.statTile("Average order", MoneyUtil.format(stats.averageOrderValue()),
                        "Per delivered order", "stat-tile-accent-blue"),
                UiFactory.statTile("Customers", String.valueOf(stats.customers()),
                        stats.totalUsers() + " accounts in total", "stat-tile-accent-amber"),
                UiFactory.statTile("Restaurants", String.valueOf(stats.restaurants()),
                        stats.pendingRestaurants() + " awaiting approval", null),
                UiFactory.statTile("Riders online", String.valueOf(stats.onlineRiders()),
                        stats.riders() + " approved riders", null));
    }

    /** The things an admin still has to do, each linking to the screen that does it. */
    private void renderActions(AdminDashboardStats stats) {
        actionsBox.getChildren().clear();
        int count = 0;

        if (stats.awaitingRider() > 0) {
            actionsBox.getChildren().add(actionRow(
                    stats.awaitingRider() + (stats.awaitingRider() == 1
                            ? " order needs a rider" : " orders need a rider"),
                    "Packed and waiting at the restaurant.",
                    "Assign riders",
                    () -> router.showRoot(FxmlView.ADMIN_ASSIGNMENT, "Rider assignment",
                            "Give ready orders to online riders")));
            count += stats.awaitingRider();
        }

        if (stats.pendingRestaurants() > 0) {
            actionsBox.getChildren().add(actionRow(
                    stats.pendingRestaurants() + (stats.pendingRestaurants() == 1
                            ? " restaurant is awaiting approval"
                            : " restaurants are awaiting approval"),
                    "They stay invisible to customers until approved.",
                    "Review restaurants",
                    () -> router.showRoot(FxmlView.ADMIN_RESTAURANTS, "Restaurant management",
                            "Approve, reject and monitor restaurants")));
            count += stats.pendingRestaurants();
        }

        if (stats.pendingRiders() > 0) {
            actionsBox.getChildren().add(actionRow(
                    stats.pendingRiders() + (stats.pendingRiders() == 1
                            ? " rider is awaiting approval" : " riders are awaiting approval"),
                    "They cannot go online until approved.",
                    "Review riders",
                    () -> router.showRoot(FxmlView.ADMIN_RIDERS, "Rider management",
                            "Approve, suspend and monitor riders")));
            count += stats.pendingRiders();
        }

        if (stats.openComplaints() > 0) {
            actionsBox.getChildren().add(actionRow(
                    stats.openComplaints() + (stats.openComplaints() == 1
                            ? " complaint is open" : " complaints are open"),
                    "Customers are waiting to hear back.",
                    "Open complaints",
                    () -> router.showRoot(FxmlView.ADMIN_COMPLAINTS, "Complaints",
                            "What customers have reported")));
            count += stats.openComplaints();
        }

        actionCount.setText(String.valueOf(count));

        if (actionsBox.getChildren().isEmpty()) {
            actionsBox.getChildren().add(UiFactory.emptyState("✅", "Nothing needs you",
                    "No approvals, assignments or complaints are outstanding."));
        }
    }

    private HBox actionRow(String title, String detail, String buttonText, Runnable action) {
        HBox row = new HBox(10);
        row.getStyleClass().add("card-flat");
        row.setAlignment(Pos.CENTER_LEFT);

        VBox text = new VBox(2);
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("h4");
        text.getChildren().addAll(titleLabel, UiFactory.muted(detail));

        Button button = new Button(buttonText);
        button.getStyleClass().addAll("button", "btn-secondary", "btn-small");
        button.setOnAction(event -> action.run());

        row.getChildren().addAll(text, UiFactory.spacer(), button);
        return row;
    }

    private void renderStatusBreakdown(AdminDashboardStats stats) {
        statusBox.getChildren().clear();
        int max = List.of(OrderStatus.values()).stream()
                .mapToInt(stats::countOf).max().orElse(1);

        for (OrderStatus status : OrderStatus.values()) {
            int count = stats.countOf(status);
            if (count == 0) {
                continue;
            }

            HBox row = new HBox(9);
            row.setAlignment(Pos.CENTER_LEFT);

            Label badge = UiFactory.badge(status.getLabel().toUpperCase(),
                    status.badgeStyleClass());
            badge.setMinWidth(140);

            StackPane track = new StackPane();
            track.getStyleClass().add("bar-track");
            track.setAlignment(Pos.CENTER_LEFT);
            track.setPrefWidth(180);
            track.setMinWidth(180);

            StackPane fill = new StackPane();
            fill.getStyleClass().add("bar-fill");
            fill.setMaxWidth(((double) count / max) * 180);
            track.getChildren().add(fill);

            Label value = new Label(String.valueOf(count));
            value.getStyleClass().add("h4");

            row.getChildren().addAll(badge, track, UiFactory.spacer(), value);
            statusBox.getChildren().add(row);
        }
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
            name.getStyleClass().add("body-text");
            Label figure = new Label(MoneyUtil.format(row.revenue()) + "  ·  "
                    + row.completedOrders() + " orders");
            figure.getStyleClass().add("faint-text");
            header.getChildren().addAll(name, UiFactory.spacer(), figure);

            StackPane track = new StackPane();
            track.getStyleClass().add("bar-track");
            track.setAlignment(Pos.CENTER_LEFT);

            StackPane fill = new StackPane();
            fill.getStyleClass().add("bar-fill");
            double share = MoneyUtil.isPositive(best)
                    ? row.revenue().doubleValue() / best.doubleValue() : 0;
            fill.setMaxWidth(Math.max(0.02, share) * 340);
            track.getChildren().add(fill);

            block.getChildren().addAll(header, track);
            revenueBox.getChildren().add(block);
        }
    }

    private void onResetDemoData() {
        boolean confirmed = AlertUtil.confirm("Reset all demo data?",
                "Every account, restaurant, menu, order, review and coupon returns to how it "
                        + "looked when the application started. Anything created during this "
                        + "session, including orders placed and accounts registered, is "
                        + "discarded. This cannot be undone.",
                "Reset demo data");
        if (!confirmed) {
            return;
        }

        adminService.resetDemoData();
        AlertUtil.success("Demo data reset",
                "The original demo dataset has been restored. Every dashboard now shows the "
                        + "data exactly as it was at startup.");
        render();
    }
}
