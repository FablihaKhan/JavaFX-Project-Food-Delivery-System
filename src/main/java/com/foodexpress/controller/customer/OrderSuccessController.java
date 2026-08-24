package com.foodexpress.controller.customer;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.Payment;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.service.OrderService;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The confirmation shown straight after an order is placed.
 *
 * <p>Read-only: it reports what the {@code CheckoutService} produced, including the payment
 * outcome and the immutable item snapshots recorded on the order.</p>
 */
public class OrderSuccessController {

    private final OrderService orderService;
    private final ContentRouter router;

    @FXML private Label orderNumberLabel;
    @FXML private Label summaryLabel;
    @FXML private Label etaLabel;
    @FXML private VBox stepsBox;
    @FXML private VBox paymentBox;
    @FXML private VBox itemsBox;
    @FXML private VBox totalsBox;
    @FXML private Button trackButton;
    @FXML private Button browseButton;

    private Order order;

    public OrderSuccessController(OrderService orderService, ContentRouter router) {
        this.orderService = orderService;
        this.router = router;
    }

    @FXML
    private void initialize() {
        browseButton.setOnAction(event -> router.showRoot(FxmlView.CUSTOMER_HOME,
                "Browse restaurants", "Find something to eat near you"));
    }

    /** Called by the router with the order that was just placed. */
    public void showOrder(long orderId) {
        this.order = orderService.require(orderId);

        orderNumberLabel.setText("Order " + order.getOrderNumber());
        summaryLabel.setText(order.getTotalQuantity() + " items from " + order.getRestaurantName()
                + ", delivering to " + order.getDeliveryAddressLabel() + ".");
        etaLabel.setText("Estimated delivery by "
                + DateTimeUtil.formatTime(order.getEstimatedDeliveryAt()));

        trackButton.setOnAction(event -> router.showRoot(FxmlView.CUSTOMER_ORDERS,
                "Your orders", "Track what is on its way"));

        renderSteps();
        renderPayment();
        renderItems();
        renderTotals();
    }

    /** The road ahead, so the customer knows what to expect next. */
    private void renderSteps() {
        stepsBox.getChildren().clear();
        int index = 1;
        for (OrderStatus status : new OrderStatus[]{
                OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY_FOR_PICKUP,
                OrderStatus.RIDER_ASSIGNED, OrderStatus.DELIVERED}) {

            HBox row = new HBox(11);
            row.setAlignment(Pos.CENTER_LEFT);

            Label number = new Label(String.valueOf(index++));
            number.getStyleClass().add("badge");
            number.getStyleClass().add("badge-neutral");
            number.setMinWidth(24);
            number.setAlignment(Pos.CENTER);

            VBox details = new VBox(1);
            Label title = new Label(status.getLabel());
            title.getStyleClass().add("h4");
            details.getChildren().addAll(title, UiFactory.muted(status.getDescription()));

            row.getChildren().addAll(number, details);
            stepsBox.getChildren().add(row);
        }
    }

    private void renderPayment() {
        paymentBox.getChildren().clear();
        Payment payment = order.getPayment();
        if (payment == null) {
            paymentBox.getChildren().add(UiFactory.muted("No payment was recorded."));
            return;
        }

        HBox statusRow = new HBox(9);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        Label method = new Label(payment.getMethod().getLabel());
        method.getStyleClass().add("h4");
        statusRow.getChildren().addAll(method,
                UiFactory.badge(payment.getStatus().getLabel().toUpperCase(),
                        payment.getStatus().badgeStyleClass()));

        paymentBox.getChildren().add(statusRow);
        paymentBox.getChildren().add(UiFactory.muted(payment.getMethod().isPaidOnDelivery()
                ? "Please have " + MoneyUtil.format(payment.getAmount())
                + " ready for the rider."
                : "A simulated payment of " + MoneyUtil.format(payment.getAmount())
                + " was authorised."));
        paymentBox.getChildren().add(UiFactory.faint(
                "Demo reference " + payment.getTransactionReference()
                        + " · no real payment gateway was contacted"));
    }

    private void renderItems() {
        itemsBox.getChildren().clear();
        for (OrderItem item : order.getItems()) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);

            Label quantity = new Label(item.getQuantity() + " ×");
            quantity.getStyleClass().add("h4");
            quantity.setMinWidth(34);

            VBox details = new VBox(1);
            Label name = new Label(item.getItemName());
            name.getStyleClass().add("body-text");
            details.getChildren().add(name);
            if (item.hasSpecialInstructions()) {
                details.getChildren().add(UiFactory.faint(item.getSpecialInstructions()));
            }

            Label total = new Label(MoneyUtil.format(item.getLineTotal()));
            total.getStyleClass().add("money-text");

            row.getChildren().addAll(quantity, details, UiFactory.spacer(), total);
            itemsBox.getChildren().add(row);
        }
    }

    private void renderTotals() {
        totalsBox.getChildren().clear();
        totalsBox.getChildren().add(UiFactory.summaryRow("Subtotal",
                MoneyUtil.format(order.getSubtotal()), false));

        if (order.hasDiscount()) {
            totalsBox.getChildren().add(UiFactory.summaryRow(
                    "Discount (" + order.getAppliedCouponCode() + ")",
                    "− " + MoneyUtil.format(order.getDiscount()), true));
        }

        totalsBox.getChildren().add(UiFactory.summaryRow("Delivery fee",
                MoneyUtil.isZero(order.getDeliveryFee())
                        ? "Free" : MoneyUtil.format(order.getDeliveryFee()),
                MoneyUtil.isZero(order.getDeliveryFee())));
        totalsBox.getChildren().add(UiFactory.summaryRow("Service fee",
                MoneyUtil.format(order.getServiceFee()), false));
        totalsBox.getChildren().add(UiFactory.totalRow("Total",
                MoneyUtil.format(order.getGrandTotal())));
    }
}
