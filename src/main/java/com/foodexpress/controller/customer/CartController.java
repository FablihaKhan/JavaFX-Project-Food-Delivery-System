package com.foodexpress.controller.customer;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.dto.CartTotals;
import com.foodexpress.dto.CouponApplication;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Cart;
import com.foodexpress.model.CartItem;
import com.foodexpress.model.Coupon;
import com.foodexpress.service.CartService;
import com.foodexpress.service.CouponService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The customer's cart: quantities, notes, coupon and the running total.
 *
 * <p>Every figure on this screen comes from {@link CartService#totalsFor(long)}. The controller
 * never adds anything up itself, which is what makes the displayed total and the charged total
 * the same number by construction.</p>
 */
public class CartController {

    private final CartService cartService;
    private final CouponService couponService;
    private final SessionManager session;
    private final ContentRouter router;

    @FXML private HBox cartLayout;
    @FXML private Label restaurantLabel;
    @FXML private Button clearCartButton;
    @FXML private VBox minimumWarning;
    @FXML private Label minimumWarningLabel;
    @FXML private VBox itemsBox;
    @FXML private VBox summaryPanel;
    @FXML private TextField couponField;
    @FXML private Button applyCouponButton;
    @FXML private Label couponMessage;
    @FXML private HBox availableCoupons;
    @FXML private VBox totalsBox;
    @FXML private Button checkoutButton;
    @FXML private Button continueShoppingButton;
    @FXML private StackPane statePane;

    public CartController(CartService cartService, CouponService couponService,
                          SessionManager session, ContentRouter router) {
        this.cartService = cartService;
        this.couponService = couponService;
        this.session = session;
        this.router = router;
    }

    @FXML
    private void initialize() {
        clearCartButton.setOnAction(event -> onClearCart());
        applyCouponButton.setOnAction(event -> onApplyCoupon());
        checkoutButton.setOnAction(event -> onCheckout());
        continueShoppingButton.setOnAction(event ->
                router.showRoot(FxmlView.CUSTOMER_HOME, "Browse restaurants",
                        "Find something to eat near you"));

        couponField.setOnAction(event -> onApplyCoupon());
        renderCouponChips();
        render();
    }

    private long customerId() {
        return session.requireCustomer().getId();
    }

    // =========================================================================
    // Rendering
    // =========================================================================

    private void render() {
        Cart cart = cartService.cartOf(customerId());

        boolean empty = cart.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        cartLayout.setVisible(!empty);
        cartLayout.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyStateWithAction("🛒",
                    "Your cart is empty",
                    "Browse the restaurants and add something you fancy. Your cart holds food "
                            + "from one restaurant at a time.",
                    "Browse restaurants",
                    () -> router.showRoot(FxmlView.CUSTOMER_HOME, "Browse restaurants",
                            "Find something to eat near you")));
            return;
        }

        restaurantLabel.setText(cart.getRestaurantName());
        renderItems(cart);
        renderTotals();
        renderMinimumWarning();
    }

    private void renderItems(Cart cart) {
        itemsBox.getChildren().clear();
        for (CartItem line : cart.getItems()) {
            itemsBox.getChildren().add(cartRow(line));
        }
    }

    /** One line of the cart: thumbnail, name, note, stepper and line total. */
    private HBox cartRow(CartItem line) {
        HBox row = new HBox(13);
        row.getStyleClass().add("cart-row");
        row.setAlignment(Pos.CENTER_LEFT);

        StackPane thumb = new StackPane(new Label(line.getGlyph()));
        thumb.getStyleClass().addAll("item-thumb", "item-thumb-small");

        VBox details = new VBox(3);
        HBox.setHgrow(details, javafx.scene.layout.Priority.ALWAYS);

        Label name = new Label(line.getItemName());
        name.getStyleClass().add("menu-item-name");
        Label unit = new Label(MoneyUtil.format(line.getUnitPrice()) + " each");
        unit.getStyleClass().add("muted-text");
        details.getChildren().addAll(name, unit);

        if (line.hasSpecialInstructions()) {
            Label note = new Label("Note: " + line.getSpecialInstructions());
            note.getStyleClass().add("faint-text");
            note.setWrapText(true);
            details.getChildren().add(note);
        }

        Button addNote = new Button(line.hasSpecialInstructions() ? "Edit note" : "Add note");
        addNote.getStyleClass().addAll("button", "btn-link");
        addNote.setOnAction(event -> onEditNote(line));
        details.getChildren().add(addNote);

        HBox stepper = new HBox(6);
        stepper.setAlignment(Pos.CENTER);

        Button minus = new Button("−");
        minus.getStyleClass().addAll("button", "btn-neutral", "btn-small");
        minus.setOnAction(event -> act(() -> cartService.decreaseQuantity(
                customerId(), line.getMenuItemId())));

        Label quantity = new Label(String.valueOf(line.getQuantity()));
        quantity.getStyleClass().add("h4");
        quantity.setMinWidth(26);
        quantity.setAlignment(Pos.CENTER);

        Button plus = new Button("+");
        plus.getStyleClass().addAll("button", "btn-neutral", "btn-small");
        plus.setOnAction(event -> act(() -> cartService.increaseQuantity(
                customerId(), line.getMenuItemId())));

        stepper.getChildren().addAll(minus, quantity, plus);

        Label lineTotal = new Label(MoneyUtil.format(line.getLineTotal()));
        lineTotal.getStyleClass().add("money-text");
        lineTotal.setMinWidth(96);
        lineTotal.setAlignment(Pos.CENTER_RIGHT);

        Button remove = new Button("✕");
        remove.getStyleClass().addAll("button", "btn-ghost", "btn-small");
        remove.setOnAction(event -> onRemove(line));

        row.getChildren().addAll(thumb, details, stepper, lineTotal, remove);
        return row;
    }

    private void renderTotals() {
        CartTotals totals = cartService.totalsFor(customerId());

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
        totalsBox.getChildren().add(UiFactory.totalRow("Total",
                MoneyUtil.format(totals.grandTotal())));

        if (totals.hasCoupon()) {
            couponField.setText(totals.appliedCouponCode());
        }
    }

    private void renderMinimumWarning() {
        String shortfall = cartService.minimumOrderShortfall(customerId());
        boolean below = shortfall != null;

        minimumWarning.setVisible(below);
        minimumWarning.setManaged(below);
        minimumWarningLabel.setText(below ? shortfall : "");
        checkoutButton.setDisable(below);
    }

    /** Chips for the coupons a customer could use, so codes need not be memorised. */
    private void renderCouponChips() {
        availableCoupons.getChildren().clear();
        for (Coupon coupon : couponService.availableCoupons()) {
            Label chip = new Label(coupon.getCode());
            chip.getStyleClass().add("chip");
            chip.setTooltip(new javafx.scene.control.Tooltip(
                    coupon.getBenefitLabel() + "\n" + coupon.getConditionLabel()));
            chip.setOnMouseClicked(event -> {
                couponField.setText(coupon.getCode());
                onApplyCoupon();
            });
            availableCoupons.getChildren().add(chip);
        }
    }

    // =========================================================================
    // Actions
    // =========================================================================

    /** Runs a cart operation and re-renders, reporting any rule breach to the customer. */
    private void act(Runnable operation) {
        try {
            operation.run();
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        render();
    }

    private void onRemove(CartItem line) {
        boolean confirmed = AlertUtil.confirm("Remove this item?",
                "Remove " + line.getItemName() + " from your cart?", "Remove");
        if (confirmed) {
            act(() -> cartService.removeItem(customerId(), line.getMenuItemId()));
        }
    }

    private void onEditNote(CartItem line) {
        AlertUtil.prompt("Special instructions",
                        "Anything the kitchen should know about " + line.getItemName() + "?",
                        line.getSpecialInstructions())
                .ifPresent(note -> act(() -> cartService.setSpecialInstructions(
                        customerId(), line.getMenuItemId(), note)));
    }

    private void onClearCart() {
        boolean confirmed = AlertUtil.confirm("Clear your cart?",
                "This removes every item from your cart. It cannot be undone.", "Clear cart");
        if (confirmed) {
            act(() -> cartService.clear(customerId()));
        }
    }

    private void onApplyCoupon() {
        String code = couponField.getText();
        if (code == null || code.isBlank()) {
            cartService.removeCoupon(customerId());
            showCouponMessage(null, false);
            render();
            return;
        }

        CouponApplication application = cartService.applyCoupon(customerId(), code);
        showCouponMessage(application.message(), application.accepted());
        render();
    }

    private void showCouponMessage(String message, boolean accepted) {
        boolean show = message != null && !message.isBlank();
        couponMessage.setVisible(show);
        couponMessage.setManaged(show);
        couponMessage.setText(show ? message : "");
        couponMessage.getStyleClass().setAll(accepted ? "success-text" : "error-text");
    }

    private void onCheckout() {
        router.push(FxmlView.CUSTOMER_CHECKOUT, "Checkout",
                "Confirm your address and pay");
    }
}
