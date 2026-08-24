package com.foodexpress.controller.restaurant;

import java.util.List;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.dto.SalesSummary;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.service.AnalyticsService;
import com.foodexpress.service.OrderService;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.session.SessionManager;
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
 * The manager's sales summary.
 *
 * <p>Every figure is recomputed by {@link AnalyticsService} from the live orders each time the
 * screen opens, so nothing here can drift out of date.</p>
 */
public class SalesAnalyticsController {

    private final RestaurantService restaurantService;
    private final AnalyticsService analyticsService;
    private final OrderService orderService;
    private final SessionManager session;

    @FXML private FlowPane statsPane;
    @FXML private VBox topItemsBox;
    @FXML private VBox breakdownBox;
    @FXML private VBox ordersBox;

    public SalesAnalyticsController(RestaurantService restaurantService,
                                    AnalyticsService analyticsService, OrderService orderService,
                                    SessionManager session) {
        this.restaurantService = restaurantService;
        this.analyticsService = analyticsService;
        this.orderService = orderService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        Restaurant restaurant =
                restaurantService.requireForManager(session.requireManager().getId());
        SalesSummary sales = analyticsService.salesFor(restaurant.getId());

        renderStats(sales);
        renderTopItems(sales);
        renderBreakdown(sales);
        renderDeliveredOrders(restaurant);
    }

    private void renderStats(SalesSummary sales) {
        statsPane.getChildren().setAll(
                UiFactory.statTile("Gross revenue", MoneyUtil.format(sales.grossRevenue()),
                        "From " + sales.completedOrders() + " delivered orders",
                        "stat-tile-accent-green"),
                UiFactory.statTile("Food revenue", MoneyUtil.format(sales.netFoodRevenue()),
                        "After discounts, before fees", "stat-tile-accent-blue"),
                UiFactory.statTile("Average order", MoneyUtil.format(sales.averageOrderValue()),
                        "Per delivered order", "stat-tile-accent-brand"),
                UiFactory.statTile("Discounts given", MoneyUtil.format(sales.discountsGiven()),
                        "Through coupons", "stat-tile-accent-amber"),
                UiFactory.statTile("Completion rate",
                        String.format("%.0f%%", sales.completionRate() * 100),
                        "Delivered vs cancelled", null),
                UiFactory.statTile("Rating",
                        sales.reviewCount() == 0 ? "-"
                                : String.format("%.1f", sales.averageRating()),
                        sales.reviewCount() + " reviews", null));
    }

    private void renderTopItems(SalesSummary sales) {
        topItemsBox.getChildren().clear();

        if (sales.topItems().isEmpty()) {
            topItemsBox.getChildren().add(UiFactory.emptyState("📈", "No sales yet",
                    "Best sellers appear here once orders have been delivered."));
            return;
        }

        int best = sales.topItems().get(0).quantity();
        for (SalesSummary.TopItem item : sales.topItems()) {
            VBox row = new VBox(5);

            HBox header = new HBox(9);
            header.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(item.name());
            name.getStyleClass().add("body-text");
            Label figure = new Label(item.quantity() + " sold  ·  "
                    + MoneyUtil.format(item.revenue()));
            figure.getStyleClass().add("faint-text");
            header.getChildren().addAll(name, UiFactory.spacer(), figure);

            StackPane track = new StackPane();
            track.getStyleClass().add("bar-track");
            track.setAlignment(Pos.CENTER_LEFT);
            StackPane fill = new StackPane();
            fill.getStyleClass().add("bar-fill");
            fill.setMaxWidth(Math.max(0.06, (double) item.quantity() / best) * 340);
            track.getChildren().add(fill);

            row.getChildren().addAll(header, track);
            topItemsBox.getChildren().add(row);
        }
    }

    private void renderBreakdown(SalesSummary sales) {
        breakdownBox.getChildren().setAll(
                UiFactory.summaryRow("Delivered", String.valueOf(sales.completedOrders()), false),
                UiFactory.summaryRow("Still in progress", String.valueOf(sales.activeOrders()),
                        false),
                UiFactory.summaryRow("Cancelled or rejected",
                        String.valueOf(sales.cancelledOrders()), false),
                UiFactory.divider(),
                UiFactory.summaryRow("Total orders", String.valueOf(sales.totalOrders()), false));
    }

    private void renderDeliveredOrders(Restaurant restaurant) {
        List<Order> delivered = orderService.ordersOfRestaurant(restaurant.getId()).stream()
                .filter(order -> order.getStatus() == OrderStatus.DELIVERED)
                .toList();

        ordersBox.getChildren().clear();

        if (delivered.isEmpty()) {
            ordersBox.getChildren().add(UiFactory.emptyState("🧾", "No delivered orders yet",
                    "Completed orders are listed here with what each one earned."));
            return;
        }

        for (Order order : delivered) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("card-flat");

            VBox details = new VBox(2);
            Label header = new Label(order.getOrderNumber() + "  ·  " + order.getCustomerName());
            header.getStyleClass().add("h4");
            Label items = new Label(order.getItemsSummary());
            items.getStyleClass().add("muted-text");
            items.setWrapText(true);
            details.getChildren().addAll(header, items);

            VBox money = new VBox(1);
            money.setAlignment(Pos.CENTER_RIGHT);
            Label total = new Label(MoneyUtil.format(order.getGrandTotal()));
            total.getStyleClass().add("money-text");
            money.getChildren().addAll(total,
                    UiFactory.faint(DateTimeUtil.formatDate(order.getDeliveredAt())));

            row.getChildren().addAll(details, UiFactory.spacer(), money);
            ordersBox.getChildren().add(row);
        }
    }
}
