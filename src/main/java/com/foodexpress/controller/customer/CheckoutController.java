package com.foodexpress.controller.customer;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.dto.CartTotals;
import com.foodexpress.dto.PlaceOrderRequest;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Address;
import com.foodexpress.model.Cart;
import com.foodexpress.model.CartItem;
import com.foodexpress.model.Customer;
import com.foodexpress.model.Order;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.service.CartService;
import com.foodexpress.service.CheckoutService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Confirming an order: pick an address, pick a simulated payment method, place it.
 *
 * <p>The summary shown here is recomputed by {@link CartService}, and
 * {@link CheckoutService} recomputes it again when the order is actually placed. The screen
 * submits only choices, never amounts.</p>
 *
 * <p>Placing an order runs on a background {@link Task} because it is the one operation in the
 * demo with a deliberate pause: the simulated payment authorisation.</p>
 */
public class CheckoutController {

    /** How long the simulated payment authorisation appears to take. */
    private static final long PAYMENT_SIMULATION_MS = 900;

    private final CartService cartService;
    private final CheckoutService checkoutService;
    private final SessionManager session;
    private final ContentRouter router;

    @FXML private Button backButton;
    @FXML private VBox addressBox;
    @FXML private TextField deliveryNoteField;
    @FXML private VBox paymentBox;
    @FXML private CheckBox simulateFailureCheck;
    @FXML private Label restaurantLabel;
    @FXML private VBox itemsBox;
    @FXML private VBox totalsBox;
    @FXML private Button placeOrderButton;
    @FXML private HBox busyRow;
    @FXML private Label busyLabel;
    @FXML private StackPane statePane;

    private final ToggleGroup addressGroup = new ToggleGroup();
    private final ToggleGroup paymentGroup = new ToggleGroup();

    public CheckoutController(CartService cartService, CheckoutService checkoutService,
                              SessionManager session, ContentRouter router) {
        this.cartService = cartService;
        this.checkoutService = checkoutService;
        this.session = session;
        this.router = router;
    }

    @FXML
    private void initialize() {
        backButton.setOnAction(event -> router.back());
        placeOrderButton.setOnAction(event -> onPlaceOrder());

        Customer customer = session.requireCustomer();
        Cart cart = cartService.cartOf(customer.getId());

        if (cart.isEmpty()) {
            showEmptyCart();
            return;
        }

        renderAddresses(customer);
        renderPaymentMethods();
        renderItems(cart);
        renderTotals();
    }

    // =========================================================================
    // Rendering
    // =========================================================================

    private void showEmptyCart() {
        statePane.setVisible(true);
        statePane.setManaged(true);
        statePane.getChildren().setAll(UiFactory.emptyStateWithAction("🛒",
                "There is nothing to check out",
                "Your cart is empty. Add some food first.",
                "Browse restaurants",
                () -> router.showRoot(FxmlView.CUSTOMER_HOME, "Browse restaurants",
                        "Find something to eat near you")));

        placeOrderButton.setDisable(true);
    }

    private void renderAddresses(Customer customer) {
        addressBox.getChildren().clear();

        if (customer.getAddresses().isEmpty()) {
            addressBox.getChildren().add(UiFactory.muted(
                    "You have no saved addresses. Add one from your profile to order."));
            placeOrderButton.setDisable(true);
            return;
        }

        for (Address address : customer.getAddresses()) {
            RadioButton choice = new RadioButton();
            choice.setToggleGroup(addressGroup);
            choice.setUserData(address);

            VBox details = new VBox(2);
            Label label = new Label(address.getLabel() + "  ·  " + address.getRecipientName());
            label.getStyleClass().add("h4");
            Label line = new Label(address.getFullAddress());
            line.getStyleClass().add("muted-text");
            line.setWrapText(true);
            details.getChildren().addAll(label, line);

            if (!address.getDeliveryNote().isBlank()) {
                details.getChildren().add(UiFactory.faint("Note: " + address.getDeliveryNote()));
            }

            HBox row = new HBox(11, choice, details);
            row.getStyleClass().add("card-flat");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setOnMouseClicked(event -> choice.setSelected(true));

            addressBox.getChildren().add(row);

            if (customer.getDefaultAddressId() != null
                    && customer.getDefaultAddressId() == address.getId()) {
                choice.setSelected(true);
            }
        }

        if (addressGroup.getSelectedToggle() == null && !customer.getAddresses().isEmpty()) {
            addressGroup.getToggles().get(0).setSelected(true);
        }
    }

    private void renderPaymentMethods() {
        paymentBox.getChildren().clear();

        for (PaymentMethod method : PaymentMethod.values()) {
            RadioButton choice = new RadioButton();
            choice.setToggleGroup(paymentGroup);
            choice.setUserData(method);

            VBox details = new VBox(2);
            Label label = new Label(method.getLabel());
            label.getStyleClass().add("h4");
            Label description = new Label(method.getDescription());
            description.getStyleClass().add("muted-text");
            details.getChildren().addAll(label, description);

            HBox row = new HBox(11, choice, details);
            row.getStyleClass().add("card-flat");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setOnMouseClicked(event -> choice.setSelected(true));

            paymentBox.getChildren().add(row);

            if (method == PaymentMethod.CASH_ON_DELIVERY) {
                choice.setSelected(true);
            }
        }
    }

    private void renderItems(Cart cart) {
        restaurantLabel.setText("From " + cart.getRestaurantName());
        itemsBox.getChildren().clear();

        for (CartItem line : cart.getItems()) {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);

            Label quantity = new Label(line.getQuantity() + " ×");
            quantity.getStyleClass().add("h4");
            quantity.setMinWidth(34);

            VBox details = new VBox(1);
            Label name = new Label(line.getItemName());
            name.getStyleClass().add("body-text");
            details.getChildren().add(name);
            if (line.hasSpecialInstructions()) {
                details.getChildren().add(UiFactory.faint(line.getSpecialInstructions()));
            }

            Label total = new Label(MoneyUtil.format(line.getLineTotal()));
            total.getStyleClass().add("money-text");

            row.getChildren().addAll(quantity, details, UiFactory.spacer(), total);
            itemsBox.getChildren().add(row);
        }
    }

    private void renderTotals() {
        CartTotals totals = cartService.totalsFor(session.requireCustomer().getId());

        totalsBox.getChildren().clear();
        totalsBox.getChildren().add(UiFactory.summaryRow("Subtotal",
                MoneyUtil.format(totals.subtotal()), false));

        if (totals.hasDiscount()) {
            totalsBox.getChildren().add(UiFactory.summaryRow(
                    "Discount (" + totals.appliedCouponCode() + ")",
                    "− " + MoneyUtil.format(totals.discount()), true));
        }

        totalsBox.getChildren().add(UiFactory.summaryRow("Delivery fee",
                totals.isDeliveryFree() ? "Free" : MoneyUtil.format(totals.deliveryFee()),
                totals.isDeliveryFree()));
        totalsBox.getChildren().add(UiFactory.summaryRow("Service fee",
                MoneyUtil.format(totals.serviceFee()), false));
        totalsBox.getChildren().add(UiFactory.divider());
        totalsBox.getChildren().add(UiFactory.totalRow("Total to pay",
                MoneyUtil.format(totals.grandTotal())));
    }

    // =========================================================================
    // Placing the order
    // =========================================================================

    private void onPlaceOrder() {
        Customer customer = session.requireCustomer();

        Address address = (Address) (addressGroup.getSelectedToggle() == null
                ? null : addressGroup.getSelectedToggle().getUserData());
        PaymentMethod method = (PaymentMethod) (paymentGroup.getSelectedToggle() == null
                ? null : paymentGroup.getSelectedToggle().getUserData());

        if (address == null) {
            AlertUtil.warn("Choose an address", "Select where the order should be delivered.");
            return;
        }
        if (method == null) {
            AlertUtil.warn("Choose a payment method", "Select how you would like to pay.");
            return;
        }

        PlaceOrderRequest request = new PlaceOrderRequest(customer.getId(), address.getId(),
                method, deliveryNoteField.getText(), simulateFailureCheck.isSelected());

        setBusy(true, method.isPaidOnDelivery()
                ? "Placing your order..."
                : "Authorising your simulated payment...");

        // The only genuinely slow-looking step in the demo, so it runs off the UI thread.
        Task<Order> placement = new Task<>() {
            @Override
            protected Order call() throws InterruptedException {
                if (!method.isPaidOnDelivery()) {
                    Thread.sleep(PAYMENT_SIMULATION_MS);
                }
                return checkoutService.placeOrder(customer, request);
            }
        };

        placement.setOnSucceeded(event -> {
            setBusy(false, null);
            Order order = placement.getValue();
            router.push(FxmlView.CUSTOMER_ORDER_SUCCESS, "Order placed",
                    "Order " + order.getOrderNumber(),
                    (OrderSuccessController controller) -> controller.showOrder(order.getId()));
        });

        placement.setOnFailed(event -> {
            setBusy(false, null);
            Throwable cause = placement.getException();
            if (cause instanceof AppException appException) {
                AlertUtil.error(appException);
            } else {
                AlertUtil.error("Could not place your order",
                        cause == null ? "An unexpected problem occurred." : cause.getMessage());
            }
        });

        Thread thread = new Thread(placement, "foodexpress-checkout");
        thread.setDaemon(true);
        thread.start();
    }

    private void setBusy(boolean busy, String message) {
        placeOrderButton.setDisable(busy);
        busyRow.setVisible(busy);
        busyRow.setManaged(busy);
        busyLabel.setText(message == null ? "" : message);
    }
}
