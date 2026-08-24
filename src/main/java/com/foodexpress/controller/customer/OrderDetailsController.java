package com.foodexpress.controller.customer;

import java.util.List;
import java.util.Optional;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.OrderStatusHistory;
import com.foodexpress.model.Payment;
import com.foodexpress.model.Review;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.ReviewTarget;
import com.foodexpress.service.OrderService;
import com.foodexpress.service.ReviewService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * One order in full: the tracking timeline, the items, the payment and the reviews.
 *
 * <p>The timeline is built from the order's own {@link OrderStatusHistory}, so what the
 * customer sees is exactly what the service recorded, with real timestamps.</p>
 */
public class OrderDetailsController {

    private final OrderService orderService;
    private final ReviewService reviewService;
    private final SessionManager session;
    private final ContentRouter router;
    private final Navigator navigator;

    @FXML private Button backButton;
    @FXML private Button cancelButton;
    @FXML private Button reviewRestaurantButton;
    @FXML private Button reviewRiderButton;
    @FXML private Label numberLabel;
    @FXML private Label statusBadge;
    @FXML private Label etaLabel;
    @FXML private Label restaurantLabel;
    @FXML private Label placedLabel;
    @FXML private VBox noticeBox;
    @FXML private Label noticeLabel;
    @FXML private VBox timelineBox;
    @FXML private VBox reviewsBox;
    @FXML private VBox deliveryBox;
    @FXML private VBox itemsBox;
    @FXML private VBox totalsBox;
    @FXML private VBox paymentBox;

    private Order order;

    public OrderDetailsController(OrderService orderService, ReviewService reviewService,
                                  SessionManager session, ContentRouter router,
                                  Navigator navigator) {
        this.orderService = orderService;
        this.reviewService = reviewService;
        this.session = session;
        this.router = router;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        backButton.setOnAction(event -> router.back());
        cancelButton.setOnAction(event -> onCancel());
        reviewRestaurantButton.setOnAction(event -> onReview(ReviewTarget.RESTAURANT));
        reviewRiderButton.setOnAction(event -> onReview(ReviewTarget.RIDER));
    }

    /** Called by the router with the order to display. */
    public void showOrder(long orderId) {
        this.order = orderService.require(orderId);
        render();
    }

    private void render() {
        renderHeader();
        renderTimeline();
        renderDelivery();
        renderItems();
        renderTotals();
        renderPayment();
        renderReviews();
        renderActions();
    }

    // =========================================================================
    // Header
    // =========================================================================

    private void renderHeader() {
        numberLabel.setText(order.getOrderNumber());
        restaurantLabel.setText(order.getRestaurantName());
        placedLabel.setText("Placed " + DateTimeUtil.format(order.getPlacedAt())
                + "  ·  " + order.getTotalQuantity() + " items");

        statusBadge.setText(order.getStatus().getLabel().toUpperCase());
        statusBadge.getStyleClass().setAll("badge", order.getStatus().badgeStyleClass());

        boolean showEta = order.getStatus().isActive() && order.getEstimatedDeliveryAt() != null;
        etaLabel.setVisible(showEta);
        etaLabel.setManaged(showEta);
        if (showEta) {
            etaLabel.setText("Estimated by "
                    + DateTimeUtil.formatTime(order.getEstimatedDeliveryAt()));
        }

        boolean ended = order.getStatus() == OrderStatus.CANCELLED
                || order.getStatus() == OrderStatus.REJECTED;
        noticeBox.setVisible(ended);
        noticeBox.setManaged(ended);
        if (ended) {
            noticeLabel.setText(order.getStatus() == OrderStatus.CANCELLED
                    ? "This order was cancelled. " + order.getCancellationReason()
                    : "The restaurant could not take this order. "
                    + order.getCancellationReason());
        }
    }

    // =========================================================================
    // Timeline
    // =========================================================================

    /**
     * The visual progress timeline.
     *
     * <p>A cancelled or rejected order shows its real history instead of the normal route,
     * because the remaining steps never happened.</p>
     */
    private void renderTimeline() {
        timelineBox.getChildren().clear();

        if (order.getStatus() == OrderStatus.CANCELLED
                || order.getStatus() == OrderStatus.REJECTED) {
            List<OrderStatusHistory> history = order.getStatusHistory();
            for (int i = 0; i < history.size(); i++) {
                OrderStatusHistory entry = history.get(i);
                boolean last = i == history.size() - 1;
                timelineBox.getChildren().add(timelineStep(
                        entry.getStatus().getLabel(),
                        entry.getNote(),
                        DateTimeUtil.format(entry.getChangedAt()),
                        last && entry.getStatus() != OrderStatus.DELIVERED
                                ? StepState.CANCELLED : StepState.DONE,
                        !last));
            }
            return;
        }

        OrderStatus[] route = OrderStatus.trackingSequence();
        int currentIndex = indexOf(route, order.getStatus());

        for (int i = 0; i < route.length; i++) {
            OrderStatus step = route[i];
            Optional<OrderStatusHistory> entry = order.findHistoryFor(step);

            StepState state;
            if (entry.isPresent() && i < currentIndex) {
                state = StepState.DONE;
            } else if (i == currentIndex) {
                state = StepState.CURRENT;
            } else {
                state = StepState.PENDING;
            }

            timelineBox.getChildren().add(timelineStep(
                    step.getLabel(),
                    entry.map(OrderStatusHistory::getNote).orElse(step.getDescription()),
                    entry.map(h -> DateTimeUtil.format(h.getChangedAt())).orElse(""),
                    state,
                    i < route.length - 1));
        }
    }

    private static int indexOf(OrderStatus[] route, OrderStatus status) {
        for (int i = 0; i < route.length; i++) {
            if (route[i] == status) {
                return i;
            }
        }
        return -1;
    }

    /** Whether a timeline step is finished, happening now, still to come, or cut short. */
    private enum StepState {
        DONE, CURRENT, PENDING, CANCELLED
    }

    private HBox timelineStep(String title, String detail, String time, StepState state,
                              boolean drawConnector) {
        HBox row = new HBox(13);
        row.getStyleClass().add("timeline-step");

        VBox marker = new VBox();
        marker.setAlignment(Pos.TOP_CENTER);

        StackPane dot = new StackPane();
        dot.getStyleClass().add("timeline-dot");
        Label glyph = new Label(switch (state) {
            case DONE -> "✓";
            case CURRENT -> "●";
            case CANCELLED -> "✕";
            case PENDING -> "";
        });
        dot.getChildren().add(glyph);

        switch (state) {
            case DONE -> dot.getStyleClass().add("done");
            case CURRENT -> dot.getStyleClass().add("current");
            case CANCELLED -> dot.getStyleClass().add("cancelled");
            case PENDING -> { /* the default grey dot */ }
        }
        marker.getChildren().add(dot);

        if (drawConnector) {
            Region connector = new Region();
            connector.getStyleClass().add("timeline-connector");
            if (state == StepState.DONE) {
                connector.getStyleClass().add("done");
            }
            marker.getChildren().add(connector);
        }

        VBox text = new VBox(2);
        text.setPadding(new javafx.geometry.Insets(0, 0, 14, 0));

        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("timeline-title");
        if (state == StepState.PENDING) {
            titleLabel.getStyleClass().add("pending");
        }

        Label detailLabel = new Label(detail);
        detailLabel.getStyleClass().add("muted-text");
        detailLabel.setWrapText(true);

        text.getChildren().addAll(titleLabel, detailLabel);
        if (!time.isBlank()) {
            Label timeLabel = new Label(time);
            timeLabel.getStyleClass().add("timeline-time");
            text.getChildren().add(timeLabel);
        }

        row.getChildren().addAll(marker, text);
        return row;
    }

    // =========================================================================
    // Panels
    // =========================================================================

    private void renderDelivery() {
        deliveryBox.getChildren().clear();

        Label label = new Label(order.getDeliveryAddressLabel());
        label.getStyleClass().add("h4");
        Label address = new Label(order.getDeliveryAddress());
        address.getStyleClass().add("muted-text");
        address.setWrapText(true);

        deliveryBox.getChildren().addAll(label, address,
                UiFactory.muted(order.getDeliveryPhone()));

        if (!order.getDeliveryNote().isBlank()) {
            deliveryBox.getChildren().add(UiFactory.faint("Note: " + order.getDeliveryNote()));
        }

        deliveryBox.getChildren().add(UiFactory.divider());
        if (order.hasRider()) {
            Label rider = new Label(order.getRiderName());
            rider.getStyleClass().add("h4");
            deliveryBox.getChildren().addAll(UiFactory.faint("YOUR RIDER"), rider);
        } else {
            deliveryBox.getChildren().add(UiFactory.muted("No rider assigned yet."));
        }
    }

    private void renderItems() {
        itemsBox.getChildren().clear();
        for (OrderItem item : order.getItems()) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);

            Label quantity = new Label(item.getQuantity() + " ×");
            quantity.getStyleClass().add("h4");
            quantity.setMinWidth(32);

            VBox details = new VBox(1);
            Label name = new Label(item.getItemName());
            name.getStyleClass().add("body-text");
            details.getChildren().add(name);
            if (item.hasSpecialInstructions()) {
                details.getChildren().add(UiFactory.faint(item.getSpecialInstructions()));
            }

            Label total = new Label(MoneyUtil.format(item.getLineTotal()));
            total.getStyleClass().add("muted-text");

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
                MoneyUtil.isZero(order.getDeliveryFee()) ? "Free"
                        : MoneyUtil.format(order.getDeliveryFee()),
                MoneyUtil.isZero(order.getDeliveryFee())));
        totalsBox.getChildren().add(UiFactory.summaryRow("Service fee",
                MoneyUtil.format(order.getServiceFee()), false));
        totalsBox.getChildren().add(UiFactory.totalRow("Total",
                MoneyUtil.format(order.getGrandTotal())));
    }

    private void renderPayment() {
        paymentBox.getChildren().clear();
        Payment payment = order.getPayment();

        if (payment == null) {
            paymentBox.getChildren().add(UiFactory.muted("No payment was recorded."));
            return;
        }

        HBox row = new HBox(9);
        row.setAlignment(Pos.CENTER_LEFT);
        Label method = new Label(payment.getMethod().getLabel());
        method.getStyleClass().add("h4");
        row.getChildren().addAll(method,
                UiFactory.badge(payment.getStatus().getLabel().toUpperCase(),
                        payment.getStatus().badgeStyleClass()));

        paymentBox.getChildren().addAll(row,
                UiFactory.muted(MoneyUtil.format(payment.getAmount())),
                UiFactory.faint("Demo reference " + payment.getTransactionReference()
                        + " · simulated payment"));
    }

    private void renderReviews() {
        reviewsBox.getChildren().clear();
        List<Review> reviews = reviewService.reviewsForOrder(order.getId());

        if (reviews.isEmpty()) {
            reviewsBox.getChildren().add(UiFactory.muted(
                    order.getStatus() == OrderStatus.DELIVERED
                            ? "You have not reviewed this order yet."
                            : "You can review an order once it has been delivered."));
            return;
        }

        for (Review review : reviews) {
            VBox card = new VBox(4);
            card.getStyleClass().add("card-flat");

            HBox header = new HBox(9);
            header.setAlignment(Pos.CENTER_LEFT);
            Label stars = new Label(review.getStars());
            stars.setStyle("-fx-text-fill: #F5A623;");
            header.getChildren().addAll(stars,
                    UiFactory.badge(review.getTarget().getLabel().toUpperCase(),
                            "badge-neutral"),
                    UiFactory.spacer(),
                    UiFactory.faint(DateTimeUtil.relative(review.getCreatedAt())));

            card.getChildren().add(header);
            if (review.hasComment()) {
                Label comment = new Label(review.getComment());
                comment.getStyleClass().add("muted-text");
                comment.setWrapText(true);
                card.getChildren().add(comment);
            }
            reviewsBox.getChildren().add(card);
        }
    }

    /** Shows only the actions that are legal for this order right now. */
    private void renderActions() {
        long customerId = session.requireCustomer().getId();

        boolean cancellable = order.isCancellableByCustomer()
                && order.getCustomerId() == customerId;
        cancelButton.setVisible(cancellable);
        cancelButton.setManaged(cancellable);

        boolean canReviewRestaurant =
                reviewService.canReview(order, customerId, ReviewTarget.RESTAURANT);
        reviewRestaurantButton.setVisible(canReviewRestaurant);
        reviewRestaurantButton.setManaged(canReviewRestaurant);

        boolean canReviewRider = reviewService.canReview(order, customerId, ReviewTarget.RIDER);
        reviewRiderButton.setVisible(canReviewRider);
        reviewRiderButton.setManaged(canReviewRider);
    }

    // =========================================================================
    // Actions
    // =========================================================================

    private void onCancel() {
        boolean confirmed = AlertUtil.confirm("Cancel this order?",
                "Order " + order.getOrderNumber() + " from " + order.getRestaurantName()
                        + " will be cancelled and the restaurant told. This cannot be undone.",
                "Cancel order");
        if (!confirmed) {
            return;
        }

        Optional<String> reason = AlertUtil.prompt("Why are you cancelling?",
                "This helps the restaurant understand what happened.", "Changed my mind");

        try {
            orderService.cancel(order.getId(), session.requireCustomer(),
                    reason.orElse("Cancelled by the customer."));
            AlertUtil.info("Order cancelled",
                    "Order " + order.getOrderNumber() + " has been cancelled.");
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        showOrder(order.getId());
    }

    private void onReview(ReviewTarget target) {
        ReviewDialogController controller = navigator.openDialog(
                FxmlView.CUSTOMER_REVIEW_DIALOG,
                target == ReviewTarget.RESTAURANT ? "Review the restaurant" : "Review the rider",
                (ReviewDialogController dialog) -> dialog.prepare(order, target));

        if (controller != null && controller.isSubmitted()) {
            showOrder(order.getId());
        }
    }
}
