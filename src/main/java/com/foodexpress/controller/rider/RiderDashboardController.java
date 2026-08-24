package com.foodexpress.controller.rider;

import java.util.List;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.dto.RiderEarnings;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.Rider;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.service.RiderService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The rider's home screen: online switch, the current job, and recent work.
 *
 * <p>The action buttons offer only the next legal step for the delivery in hand, and
 * {@link RiderService} re-checks that the assignment belongs to this rider on every call.</p>
 */
public class RiderDashboardController {

    private final RiderService riderService;
    private final SessionManager session;
    private final ContentRouter router;

    @FXML private Label nameLabel;
    @FXML private Label onlineBadge;
    @FXML private Label approvalBadge;
    @FXML private Label vehicleLabel;
    @FXML private Label hintLabel;
    @FXML private Button onlineButton;
    @FXML private FlowPane statsPane;
    @FXML private VBox activeBox;
    @FXML private VBox recentBox;
    @FXML private Button historyButton;

    public RiderDashboardController(RiderService riderService, SessionManager session,
                                    ContentRouter router) {
        this.riderService = riderService;
        this.session = session;
        this.router = router;
    }

    @FXML
    private void initialize() {
        onlineButton.setOnAction(event -> onToggleOnline());
        historyButton.setOnAction(event -> router.showRoot(FxmlView.RIDER_HISTORY,
                "Delivery history", "Everything you have delivered"));
        render();
    }

    private Rider rider() {
        return session.requireRider();
    }

    private void render() {
        renderHeader();
        renderStats();
        renderActiveDelivery();
        renderRecent();
    }

    private void renderHeader() {
        Rider rider = rider();

        nameLabel.setText(rider.getFullName());
        vehicleLabel.setText(rider.getVehicleLabel() + "  ·  " + rider.getZone());

        onlineBadge.setText(rider.isOnline() ? "ONLINE" : "OFFLINE");
        onlineBadge.getStyleClass().setAll("badge",
                rider.isOnline() ? "badge-success" : "badge-neutral");

        approvalBadge.setText(rider.getApprovalStatus().getLabel().toUpperCase());
        approvalBadge.getStyleClass().setAll("badge", switch (rider.getApprovalStatus()) {
            case APPROVED -> "badge-success";
            case PENDING -> "badge-warn";
            case SUSPENDED -> "badge-danger";
        });

        onlineButton.setText(rider.isOnline() ? "Go offline" : "Go online");
        onlineButton.getStyleClass().setAll("button",
                rider.isOnline() ? "btn-neutral" : "btn-primary");
        onlineButton.setDisable(!rider.getApprovalStatus().canDeliver() && !rider.isOnline());

        hintLabel.setText(switch (rider.getApprovalStatus()) {
            case APPROVED -> rider.isOnline()
                    ? "You are visible to dispatch and can be given a delivery."
                    : "Go online to start receiving deliveries.";
            case PENDING -> "Your account is waiting for an administrator to approve it.";
            case SUSPENDED -> "Your account is suspended, so you cannot take deliveries.";
        });
    }

    private void renderStats() {
        RiderEarnings earnings = riderService.earningsOf(rider().getId());

        statsPane.getChildren().setAll(
                UiFactory.statTile("Total earnings",
                        MoneyUtil.format(earnings.lifetimeEarnings()),
                        "Demo balance", "stat-tile-accent-green"),
                UiFactory.statTile("Deliveries",
                        String.valueOf(earnings.lifetimeDeliveries()),
                        earnings.deliveriesThisSession() + " this session",
                        "stat-tile-accent-brand"),
                UiFactory.statTile("Average per delivery",
                        MoneyUtil.format(earnings.averagePerDelivery()),
                        "This session", "stat-tile-accent-blue"),
                UiFactory.statTile("Rating",
                        earnings.ratingCount() == 0 ? "-"
                                : String.format("%.1f", earnings.rating()),
                        earnings.ratingCount() + " reviews", "stat-tile-accent-amber"));
    }

    /** The job in hand, with only the next legal step offered. */
    private void renderActiveDelivery() {
        activeBox.getChildren().clear();

        var active = riderService.activeAssignmentOf(rider().getId());
        if (active.isEmpty()) {
            activeBox.getChildren().add(UiFactory.emptyState("🛵", "No delivery right now",
                    rider().isOnline()
                            ? "You are online. Dispatch will assign you an order as soon as one "
                            + "is ready for pickup."
                            : "Go online so dispatch can assign you a delivery."));
            return;
        }

        DeliveryAssignment assignment = active.get();
        Order order = riderService.orderOf(assignment);
        activeBox.getChildren().add(deliveryCard(assignment, order));
    }

    private VBox deliveryCard(DeliveryAssignment assignment, Order order) {
        VBox card = new VBox(12);
        card.getStyleClass().add("card-flat");

        HBox header = new HBox(9);
        header.setAlignment(Pos.CENTER_LEFT);
        Label number = new Label(order.getOrderNumber());
        number.getStyleClass().add("h3");
        header.getChildren().addAll(number, UiFactory.statusBadge(order.getStatus()),
                UiFactory.spacer(),
                UiFactory.badge("You earn " + MoneyUtil.format(assignment.getEarning()),
                        "badge-success"));

        VBox pickup = new VBox(2);
        Label pickupLabel = new Label("PICK UP FROM");
        pickupLabel.getStyleClass().add("field-label");
        Label restaurant = new Label(order.getRestaurantName());
        restaurant.getStyleClass().add("h4");
        pickup.getChildren().addAll(pickupLabel, restaurant);

        VBox dropoff = new VBox(2);
        Label dropLabel = new Label("DELIVER TO");
        dropLabel.getStyleClass().add("field-label");
        Label address = new Label(order.getDeliveryAddress());
        address.getStyleClass().add("h4");
        address.setWrapText(true);
        Label contact = new Label(order.getCustomerName() + "  ·  " + order.getDeliveryPhone());
        contact.getStyleClass().add("muted-text");
        dropoff.getChildren().addAll(dropLabel, address, contact);

        if (!order.getDeliveryNote().isBlank()) {
            Label note = new Label("Note: " + order.getDeliveryNote());
            note.getStyleClass().add("error-text");
            note.setWrapText(true);
            dropoff.getChildren().add(note);
        }

        VBox items = new VBox(4);
        for (OrderItem item : order.getItems()) {
            Label line = new Label(item.getQuantity() + " × " + item.getItemName());
            line.getStyleClass().add("muted-text");
            items.getChildren().add(line);
        }

        HBox payment = new HBox(9);
        payment.setAlignment(Pos.CENTER_LEFT);
        Label collect = new Label(order.getPayment().getMethod().isPaidOnDelivery()
                ? "Collect " + MoneyUtil.format(order.getGrandTotal()) + " in cash"
                : "Already paid  ·  " + MoneyUtil.format(order.getGrandTotal()));
        collect.getStyleClass().add(order.getPayment().getMethod().isPaidOnDelivery()
                ? "money-text" : "muted-text");
        payment.getChildren().addAll(collect, UiFactory.spacer());
        payment.getChildren().addAll(actionButtons(assignment, order));

        card.getChildren().addAll(header, pickup, dropoff, UiFactory.divider(), items,
                UiFactory.divider(), payment);
        return card;
    }

    /** Only the next legal step, so a rider is never shown a button that would be refused. */
    private List<Button> actionButtons(DeliveryAssignment assignment, Order order) {
        if (!assignment.isAccepted()) {
            return List.of(button("Accept delivery", "btn-primary",
                    () -> act(() -> riderService.acceptAssignment(assignment.getId(), rider()))));
        }

        return switch (order.getStatus()) {
            case RIDER_ASSIGNED -> List.of(button("Mark picked up", "btn-primary",
                    () -> act(() -> riderService.markPickedUp(order.getId(), rider()))));
            case PICKED_UP -> List.of(button("Mark on the way", "btn-primary",
                    () -> act(() -> riderService.markOnTheWay(order.getId(), rider()))));
            case ON_THE_WAY -> List.of(button("Mark delivered", "btn-success",
                    () -> onDeliver(order)));
            default -> List.of();
        };
    }

    private Button button(String text, String styleClass, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().addAll("button", styleClass, "btn-small");
        button.setOnAction(event -> action.run());
        return button;
    }

    private void renderRecent() {
        List<DeliveryAssignment> completed =
                riderService.completedAssignmentsOf(rider().getId());

        recentBox.getChildren().clear();

        if (completed.isEmpty()) {
            recentBox.getChildren().add(UiFactory.emptyState("📦", "No deliveries yet",
                    "Completed deliveries appear here with what each one earned."));
            return;
        }

        completed.stream().limit(5).forEach(assignment -> {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("card-flat");

            VBox details = new VBox(2);
            Label header = new Label(assignment.getOrderNumber() + "  ·  "
                    + assignment.getRestaurantName());
            header.getStyleClass().add("h4");
            Label address = new Label(assignment.getDeliveryAddress());
            address.getStyleClass().add("muted-text");
            address.setWrapText(true);
            details.getChildren().addAll(header, address);

            VBox money = new VBox(1);
            money.setAlignment(Pos.CENTER_RIGHT);
            Label earning = new Label(MoneyUtil.format(assignment.getEarning()));
            earning.getStyleClass().add("money-text");
            money.getChildren().addAll(earning,
                    UiFactory.faint(DateTimeUtil.relative(assignment.getDeliveredAt())));

            row.getChildren().addAll(details, UiFactory.spacer(), money);
            recentBox.getChildren().add(row);
        });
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

    private void onToggleOnline() {
        try {
            boolean nowOnline = riderService.toggleOnline(rider().getId());
            AlertUtil.info(nowOnline ? "You are online" : "You are offline",
                    nowOnline
                            ? "Dispatch can now assign you deliveries."
                            : "You will not receive new deliveries until you go back online.");
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        render();
    }

    /** Delivering is the step that moves money, so it asks for a confirmation. */
    private void onDeliver(Order order) {
        boolean confirmed = AlertUtil.confirm("Confirm delivery?",
                order.getPayment().getMethod().isPaidOnDelivery()
                        ? "Confirm that you handed over order " + order.getOrderNumber()
                        + " and collected " + MoneyUtil.format(order.getGrandTotal())
                        + " in cash."
                        : "Confirm that you handed over order " + order.getOrderNumber() + ".",
                "Mark delivered");

        if (confirmed) {
            act(() -> riderService.markDelivered(order.getId(), rider()));
        }
    }
}
