package com.foodexpress.controller.customer;

import java.util.List;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.model.Order;
import com.foodexpress.service.OrderService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The customer's orders: what is on its way, and what has already arrived.
 *
 * <p>Reads only from {@link OrderService}, so an order placed moments ago on the checkout
 * screen — or a status just changed by a manager or rider — appears here without a restart.</p>
 */
public class OrdersController {

    /** The tabs across the top of the list. */
    private enum Filter {
        ACTIVE("On the way"),
        ALL("All orders"),
        COMPLETED("Completed");

        private final String label;

        Filter(String label) {
            this.label = label;
        }
    }

    private final OrderService orderService;
    private final SessionManager session;
    private final ContentRouter router;

    @FXML private HBox filterChips;
    @FXML private Label countLabel;
    @FXML private VBox ordersBox;
    @FXML private ScrollPane listScroll;
    @FXML private StackPane statePane;

    private Filter filter = Filter.ACTIVE;

    public OrdersController(OrderService orderService, SessionManager session,
                            ContentRouter router) {
        this.orderService = orderService;
        this.session = session;
        this.router = router;
    }

    @FXML
    private void initialize() {
        renderChips();
        render();
    }

    private void renderChips() {
        filterChips.getChildren().clear();
        for (Filter option : Filter.values()) {
            Label chip = new Label(option.label);
            chip.getStyleClass().add("chip");
            if (option == filter) {
                chip.getStyleClass().add("selected");
            }
            chip.setOnMouseClicked(event -> {
                filter = option;
                renderChips();
                render();
            });
            filterChips.getChildren().add(chip);
        }
    }

    private void render() {
        long customerId = session.requireCustomer().getId();

        List<Order> orders = switch (filter) {
            case ACTIVE -> orderService.activeOrdersOf(customerId);
            case ALL -> orderService.historyOf(customerId);
            case COMPLETED -> orderService.historyOf(customerId).stream()
                    .filter(order -> order.getStatus().isTerminal())
                    .toList();
        };

        ordersBox.getChildren().clear();
        orders.forEach(order -> ordersBox.getChildren().add(orderCard(order)));

        countLabel.setText(orders.size() == 1 ? "1 order" : orders.size() + " orders");

        boolean empty = orders.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        listScroll.setVisible(!empty);
        listScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyStateWithAction("🧾",
                    filter == Filter.ACTIVE ? "Nothing on its way" : "No orders yet",
                    filter == Filter.ACTIVE
                            ? "You have no orders in progress right now."
                            : "When you place an order it will appear here.",
                    "Browse restaurants",
                    () -> router.showRoot(FxmlView.CUSTOMER_HOME, "Browse restaurants",
                            "Find something to eat near you")));
        }
    }

    /** One row of the list: number, restaurant, status, total and time. */
    private VBox orderCard(Order order) {
        VBox card = new VBox(9);
        card.getStyleClass().add("card-flat");
        card.setStyle("-fx-cursor: hand;");
        card.setOnMouseClicked(event -> openDetails(order));

        HBox header = new HBox(9);
        header.setAlignment(Pos.CENTER_LEFT);

        Label number = new Label(order.getOrderNumber());
        number.getStyleClass().add("h4");

        header.getChildren().addAll(number, UiFactory.statusBadge(order.getStatus()),
                UiFactory.spacer(),
                UiFactory.faint(DateTimeUtil.relative(order.getPlacedAt())));

        Label restaurant = new Label(order.getRestaurantName());
        restaurant.getStyleClass().add("body-text");

        Label items = new Label(order.getItemsSummary());
        items.getStyleClass().add("muted-text");
        items.setWrapText(true);

        HBox footer = new HBox(9);
        footer.setAlignment(Pos.CENTER_LEFT);

        Label total = new Label(MoneyUtil.format(order.getGrandTotal()));
        total.getStyleClass().add("money-text");

        Label progress = new Label(order.getStatus().isActive()
                ? "Estimated by " + DateTimeUtil.formatTime(order.getEstimatedDeliveryAt())
                : order.getStatus().getDescription());
        progress.getStyleClass().add("faint-text");

        footer.getChildren().addAll(total, UiFactory.spacer(), progress);

        card.getChildren().addAll(header, restaurant, items, UiFactory.divider(), footer);
        return card;
    }

    /** Opens the full details and tracking timeline for one order. */
    private void openDetails(Order order) {
        router.push(FxmlView.CUSTOMER_ORDER_DETAILS,
                "Order " + order.getOrderNumber(),
                order.getRestaurantName() + " · " + order.getStatus().getLabel(),
                (OrderDetailsController controller) -> controller.showOrder(order.getId()));
    }
}
