package com.foodexpress.controller.restaurant;

import java.util.List;
import java.util.Optional;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.service.OrderService;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The manager's order queue.
 *
 * <p>Each card offers only the transitions that are legal from the order's current status, so
 * a manager is never presented with a button that {@link OrderService} would refuse. The
 * service checks again regardless: the buttons are a convenience, not the rule.</p>
 */
public class IncomingOrdersController {

    /** The tabs across the top of the queue. */
    private enum Filter {
        NEEDS_ACTION("Needs action"),
        IN_PROGRESS("In progress"),
        ALL("All orders"),
        COMPLETED("Completed");

        private final String label;

        Filter(String label) {
            this.label = label;
        }
    }

    private final RestaurantService restaurantService;
    private final OrderService orderService;
    private final SessionManager session;

    @FXML private HBox filterChips;
    @FXML private Label countLabel;
    @FXML private VBox ordersBox;
    @FXML private ScrollPane listScroll;
    @FXML private StackPane statePane;

    private Restaurant restaurant;
    private Filter filter = Filter.NEEDS_ACTION;

    public IncomingOrdersController(RestaurantService restaurantService,
                                    OrderService orderService, SessionManager session) {
        this.restaurantService = restaurantService;
        this.orderService = orderService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        restaurant = restaurantService.requireForManager(session.requireManager().getId());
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
        List<Order> all = orderService.ordersOfRestaurant(restaurant.getId());

        List<Order> shown = switch (filter) {
            case NEEDS_ACTION -> all.stream().filter(this::needsAction).toList();
            case IN_PROGRESS -> all.stream()
                    .filter(order -> order.getStatus().isActive()).toList();
            case COMPLETED -> all.stream()
                    .filter(order -> order.getStatus().isTerminal()).toList();
            case ALL -> all;
        };

        ordersBox.getChildren().clear();
        shown.forEach(order -> ordersBox.getChildren().add(orderCard(order)));

        countLabel.setText(shown.size() == 1 ? "1 order" : shown.size() + " orders");

        boolean empty = shown.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        listScroll.setVisible(!empty);
        listScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyState("🧾",
                    filter == Filter.NEEDS_ACTION ? "Nothing waiting on you" : "No orders here",
                    filter == Filter.NEEDS_ACTION
                            ? "Every order has been dealt with. New ones arrive here as soon as "
                            + "a customer places them."
                            : "No orders match this filter yet."));
        }
    }

    /** An order the manager can still act on right now. */
    private boolean needsAction(Order order) {
        return order.getStatus() == OrderStatus.PLACED
                || order.getStatus() == OrderStatus.ACCEPTED
                || order.getStatus() == OrderStatus.PREPARING;
    }

    // =========================================================================
    // Cards
    // =========================================================================

    private VBox orderCard(Order order) {
        VBox card = new VBox(11);
        card.getStyleClass().add("card");

        HBox header = new HBox(9);
        header.setAlignment(Pos.CENTER_LEFT);

        Label number = new Label(order.getOrderNumber());
        number.getStyleClass().add("h3");

        header.getChildren().addAll(number, UiFactory.statusBadge(order.getStatus()),
                UiFactory.spacer(),
                UiFactory.faint(DateTimeUtil.relative(order.getPlacedAt())));

        VBox customerBox = new VBox(2);
        Label customer = new Label(order.getCustomerName() + "  ·  " + order.getDeliveryPhone());
        customer.getStyleClass().add("h4");
        Label address = new Label(order.getDeliveryAddressLabel() + "  ·  "
                + order.getDeliveryAddress());
        address.getStyleClass().add("muted-text");
        address.setWrapText(true);
        customerBox.getChildren().addAll(customer, address);

        if (!order.getDeliveryNote().isBlank()) {
            customerBox.getChildren().add(UiFactory.faint("Note: " + order.getDeliveryNote()));
        }

        VBox items = new VBox(5);
        for (OrderItem item : order.getItems()) {
            HBox row = new HBox(9);
            row.setAlignment(Pos.CENTER_LEFT);

            Label quantity = new Label(item.getQuantity() + " ×");
            quantity.getStyleClass().add("h4");
            quantity.setMinWidth(32);

            VBox details = new VBox(1);
            Label name = new Label(item.getItemName());
            name.getStyleClass().add("body-text");
            details.getChildren().add(name);
            if (item.hasSpecialInstructions()) {
                Label note = new Label("↳ " + item.getSpecialInstructions());
                note.getStyleClass().add("error-text");
                details.getChildren().add(note);
            }

            Label lineTotal = new Label(MoneyUtil.format(item.getLineTotal()));
            lineTotal.getStyleClass().add("muted-text");

            row.getChildren().addAll(quantity, details, UiFactory.spacer(), lineTotal);
            items.getChildren().add(row);
        }

        HBox footer = new HBox(9);
        footer.setAlignment(Pos.CENTER_LEFT);

        VBox money = new VBox(1);
        Label total = new Label(MoneyUtil.format(order.getGrandTotal()));
        total.getStyleClass().add("summary-total-value");
        money.getChildren().addAll(total, UiFactory.faint(
                order.getPayment().getMethod().getLabel() + "  ·  "
                        + order.getPayment().getStatus().getLabel()));

        footer.getChildren().addAll(money, UiFactory.spacer());
        footer.getChildren().addAll(actionButtons(order));

        card.getChildren().addAll(header, customerBox, UiFactory.divider(), items,
                UiFactory.divider(), footer);
        return card;
    }

    /** Only the buttons for transitions that are legal from this order's status. */
    private List<Button> actionButtons(Order order) {
        return switch (order.getStatus()) {
            case PLACED -> List.of(
                    button("Reject", "btn-danger", () -> onReject(order)),
                    button("Accept order", "btn-primary", () -> act(
                            () -> orderService.accept(order.getId(), session.requireManager()))));

            case ACCEPTED -> List.of(
                    button("Start preparing", "btn-primary", () -> act(() ->
                            orderService.startPreparing(order.getId(),
                                    session.requireManager()))));

            case PREPARING -> List.of(
                    button("Mark ready for pickup", "btn-primary", () -> act(() ->
                            orderService.markReadyForPickup(order.getId(),
                                    session.requireManager()))));

            default -> List.of();
        };
    }

    private Button button(String text, String styleClass, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().addAll("button", styleClass, "btn-small");
        button.setOnAction(event -> action.run());
        return button;
    }

    // =========================================================================
    // Actions
    // =========================================================================

    private void act(Runnable operation) {
        try {
            operation.run();
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        render();
    }

    /** Rejection is destructive for the customer, so it asks for a confirmation and a reason. */
    private void onReject(Order order) {
        boolean confirmed = AlertUtil.confirm("Reject this order?",
                "Order " + order.getOrderNumber() + " from " + order.getCustomerName()
                        + " will be rejected and the customer told. This cannot be undone.",
                "Reject order");
        if (!confirmed) {
            return;
        }

        Optional<String> reason = AlertUtil.prompt("Why are you rejecting it?",
                "The customer will see this reason.", "Kitchen is too busy right now");

        act(() -> orderService.reject(order.getId(), session.requireManager(),
                reason.orElse("The restaurant could not take this order.")));
    }
}
