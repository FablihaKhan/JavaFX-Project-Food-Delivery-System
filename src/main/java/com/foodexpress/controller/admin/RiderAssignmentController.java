package com.foodexpress.controller.admin;

import java.util.List;
import java.util.Optional;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Order;
import com.foodexpress.model.Rider;
import com.foodexpress.service.AdminService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Handing ready orders to online riders.
 *
 * <p>Only orders in {@code READY_FOR_PICKUP} appear here, and only approved riders who are
 * online can be chosen. {@code RiderService} checks both again before creating the assignment.</p>
 */
public class RiderAssignmentController {

    private final AdminService adminService;
    private final SessionManager session;

    @FXML private Label summaryLabel;
    @FXML private Label availableLabel;
    @FXML private VBox ordersBox;
    @FXML private ScrollPane listScroll;
    @FXML private StackPane statePane;

    public RiderAssignmentController(AdminService adminService, SessionManager session) {
        this.adminService = adminService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        render();
    }

    private void render() {
        List<Order> waiting = adminService.ordersAwaitingRider();
        List<Rider> available = adminService.assignableRiders();

        summaryLabel.setText(waiting.size() == 1
                ? "1 order is packed and waiting for a rider"
                : waiting.size() + " orders are packed and waiting for a rider");

        availableLabel.setText(available.size() == 1
                ? "1 rider available" : available.size() + " riders available");
        availableLabel.getStyleClass().setAll("badge",
                available.isEmpty() ? "badge-danger" : "badge-success");

        ordersBox.getChildren().clear();
        waiting.forEach(order -> ordersBox.getChildren().add(orderCard(order, available)));

        boolean empty = waiting.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        listScroll.setVisible(!empty);
        listScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyState("🛵",
                    "No orders waiting for a rider",
                    "An order appears here as soon as a restaurant marks it ready for pickup."));
        }
    }

    private VBox orderCard(Order order, List<Rider> available) {
        VBox card = new VBox(11);
        card.getStyleClass().add("card");

        HBox header = new HBox(9);
        header.setAlignment(Pos.CENTER_LEFT);

        Label number = new Label(order.getOrderNumber());
        number.getStyleClass().add("h3");

        header.getChildren().addAll(number, UiFactory.statusBadge(order.getStatus()),
                UiFactory.spacer(),
                UiFactory.faint("Ready " + DateTimeUtil.relative(order.getReadyAt())));

        VBox details = new VBox(3);
        Label route = new Label(order.getRestaurantName() + "   →   "
                + order.getDeliveryAddressLabel());
        route.getStyleClass().add("h4");

        Label address = new Label(order.getDeliveryAddress());
        address.getStyleClass().add("muted-text");
        address.setWrapText(true);

        details.getChildren().addAll(route, address,
                UiFactory.faint(order.getCustomerName() + "  ·  " + order.getDeliveryPhone()
                        + "  ·  " + order.getTotalQuantity() + " items  ·  "
                        + MoneyUtil.format(order.getGrandTotal())));

        HBox footer = new HBox(9);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.getChildren().add(UiFactory.spacer());

        Button assign = new Button(available.isEmpty()
                ? "No rider available" : "Assign a rider");
        assign.getStyleClass().addAll("button",
                available.isEmpty() ? "btn-neutral" : "btn-primary", "btn-small");
        assign.setDisable(available.isEmpty());
        assign.setOnAction(event -> onAssign(order, available));
        footer.getChildren().add(assign);

        card.getChildren().addAll(header, details, UiFactory.divider(), footer);
        return card;
    }

    private void onAssign(Order order, List<Rider> available) {
        ChoiceDialog<Rider> dialog = new ChoiceDialog<>(available.get(0), available);
        dialog.setTitle("FoodExpress");
        dialog.setHeaderText("Assign a rider to " + order.getOrderNumber());
        dialog.setContentText("Rider");

        // Show each rider with the detail an admin needs to choose sensibly.
        dialog.getDialogPane().getStyleClass().add("fx-dialog");
        dialog.setSelectedItem(available.get(0));

        Optional<Rider> chosen = dialog.showAndWait();
        if (chosen.isEmpty()) {
            return;
        }

        try {
            adminService.assignRider(order.getId(), chosen.get().getId(),
                    session.requireCurrentUser());
            AlertUtil.success("Rider assigned",
                    chosen.get().getFullName() + " has been assigned to "
                            + order.getOrderNumber() + ". The rider and the customer have "
                            + "both been notified.");
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        render();
    }
}
