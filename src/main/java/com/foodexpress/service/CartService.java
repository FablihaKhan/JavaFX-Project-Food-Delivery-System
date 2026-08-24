package com.foodexpress.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import com.foodexpress.dto.CartTotals;
import com.foodexpress.dto.CouponApplication;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.model.Cart;
import com.foodexpress.model.CartItem;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.validation.Validators;

/**
 * The customer's live cart and every rule about what may go into it.
 *
 * <p>Carts are held per customer for the duration of the run. All arithmetic happens here:
 * a screen shows the {@link CartTotals} it is given and never adds anything up itself.</p>
 */
public class CartService {

    /** Platform fee: 5% of the food subtotal, capped. */
    private static final int SERVICE_FEE_PERCENT = 5;
    private static final BigDecimal SERVICE_FEE_CAP = MoneyUtil.of(30);

    /**
     * Raised when a customer adds food from a second restaurant. The screen catches this to
     * show the "clear your cart?" dialog rather than treating it as a failure.
     */
    public static class CrossRestaurantException extends BusinessRuleException {

        private final transient MenuItem attemptedItem;
        private final String currentRestaurantName;
        private final String newRestaurantName;

        public CrossRestaurantException(MenuItem attemptedItem, String currentRestaurantName,
                                        String newRestaurantName) {
            super("Your cart already has food from " + currentRestaurantName
                    + ". A cart can only hold food from one restaurant at a time.");
            this.attemptedItem = attemptedItem;
            this.currentRestaurantName = currentRestaurantName;
            this.newRestaurantName = newRestaurantName;
        }

        public MenuItem getAttemptedItem() {
            return attemptedItem;
        }

        public String getCurrentRestaurantName() {
            return currentRestaurantName;
        }

        public String getNewRestaurantName() {
            return newRestaurantName;
        }
    }

    /** One live cart per customer, for this run only. */
    private final Map<Long, Cart> cartsByCustomer = new HashMap<>();

    private final RestaurantService restaurantService;
    private final MenuService menuService;
    private final CouponService couponService;

    public CartService(RestaurantService restaurantService, MenuService menuService,
                       CouponService couponService) {
        this.restaurantService = restaurantService;
        this.menuService = menuService;
        this.couponService = couponService;
    }

    /** The customer's cart, created empty on first use. */
    public Cart cartOf(long customerId) {
        return cartsByCustomer.computeIfAbsent(customerId, Cart::new);
    }

    // =========================================================================
    // Adding and changing items
    // =========================================================================

    /**
     * Adds an item to the cart.
     *
     * @throws BusinessRuleException when the item is unavailable or its restaurant is closed
     * @throws CrossRestaurantException when the cart already holds another restaurant's food
     */
    public Cart addItem(long customerId, long menuItemId, int quantity) {
        int cleanQuantity = Validators.requireQuantity(quantity);
        MenuItem item = menuService.requireItem(menuItemId);
        Restaurant restaurant = restaurantService.require(item.getRestaurantId());

        requireOrderable(item, restaurant);

        Cart cart = cartOf(customerId);
        if (cart.conflictsWith(restaurant.getId())) {
            throw new CrossRestaurantException(item, cart.getRestaurantName(),
                    restaurant.getName());
        }

        cart.addItem(item, cleanQuantity);
        cart.bindRestaurant(restaurant.getId(), restaurant.getName());
        return cart;
    }

    /**
     * Empties the cart and then adds the item, which is what the customer chose when they
     * confirmed the cross-restaurant dialog.
     */
    public Cart clearAndAddItem(long customerId, long menuItemId, int quantity) {
        cartOf(customerId).clear();
        return addItem(customerId, menuItemId, quantity);
    }

    /**
     * Sets the quantity of a line.
     *
     * <p>Quantity cannot go below one; removing a line is {@link #removeItem} instead.</p>
     */
    public Cart updateQuantity(long customerId, long menuItemId, int quantity) {
        int cleanQuantity = Validators.requireQuantity(quantity);
        Cart cart = cartOf(customerId);

        CartItem line = cart.findItem(menuItemId).orElseThrow(
                () -> new BusinessRuleException("That item is no longer in your cart."));
        line.setQuantity(cleanQuantity);

        // Re-set the element so screens bound to the observable list repaint.
        cart.getItems().set(cart.getItems().indexOf(line), line);
        return cart;
    }

    /** Adds one to a line's quantity. */
    public Cart increaseQuantity(long customerId, long menuItemId) {
        Cart cart = cartOf(customerId);
        CartItem line = cart.findItem(menuItemId).orElseThrow(
                () -> new BusinessRuleException("That item is no longer in your cart."));
        return updateQuantity(customerId, menuItemId, line.getQuantity() + 1);
    }

    /**
     * Takes one off a line's quantity.
     *
     * <p>At a quantity of one the line is removed, which is what a customer expects from a
     * minus button rather than a silent refusal.</p>
     */
    public Cart decreaseQuantity(long customerId, long menuItemId) {
        Cart cart = cartOf(customerId);
        CartItem line = cart.findItem(menuItemId).orElseThrow(
                () -> new BusinessRuleException("That item is no longer in your cart."));

        if (line.getQuantity() <= 1) {
            return removeItem(customerId, menuItemId);
        }
        return updateQuantity(customerId, menuItemId, line.getQuantity() - 1);
    }

    public Cart removeItem(long customerId, long menuItemId) {
        Cart cart = cartOf(customerId);
        cart.removeItem(menuItemId);
        return cart;
    }

    /** Attaches a note to one line, for example "no onion". */
    public Cart setSpecialInstructions(long customerId, long menuItemId, String instructions) {
        Cart cart = cartOf(customerId);
        CartItem line = cart.findItem(menuItemId).orElseThrow(
                () -> new BusinessRuleException("That item is no longer in your cart."));

        line.setSpecialInstructions(instructions);
        cart.getItems().set(cart.getItems().indexOf(line), line);
        return cart;
    }

    public Cart clear(long customerId) {
        Cart cart = cartOf(customerId);
        cart.clear();
        return cart;
    }

    // =========================================================================
    // Coupons
    // =========================================================================

    /**
     * Tries a coupon against the cart and remembers it when it applies.
     *
     * @return the outcome, so the screen can show why a coupon was refused
     */
    public CouponApplication applyCoupon(long customerId, String code) {
        Cart cart = cartOf(customerId);
        CouponApplication application = couponService.apply(code, cart.getSubtotal());

        if (application.accepted()) {
            cart.setAppliedCouponCode(application.code());
        } else {
            cart.clearCoupon();
        }
        return application;
    }

    public Cart removeCoupon(long customerId) {
        Cart cart = cartOf(customerId);
        cart.clearCoupon();
        return cart;
    }

    // =========================================================================
    // Totals
    // =========================================================================

    /**
     * Recomputes the whole money breakdown from the cart's current contents.
     *
     * <p>Called on every change, and again at checkout, so nothing a screen displays can
     * become the number that is charged.</p>
     */
    public CartTotals totalsFor(long customerId) {
        Cart cart = cartOf(customerId);
        if (cart.isEmpty()) {
            return CartTotals.empty();
        }

        BigDecimal subtotal = cart.getSubtotal();
        Restaurant restaurant = restaurantService.require(cart.getRestaurantId());
        BigDecimal deliveryFee = restaurant.getDeliveryFee();

        CouponApplication coupon = couponService.apply(cart.getAppliedCouponCode(), subtotal);
        BigDecimal discount = MoneyUtil.ZERO;
        String couponCode = null;

        if (coupon.accepted()) {
            couponCode = coupon.code();
            discount = coupon.discount();
            if (coupon.freeDelivery()) {
                deliveryFee = MoneyUtil.ZERO;
            }
        } else if (cart.hasCoupon()) {
            // The cart no longer qualifies, e.g. after removing an item. Drop the coupon so the
            // customer is never charged as if it still applied.
            cart.clearCoupon();
        }

        BigDecimal serviceFee = MoneyUtil.min(
                MoneyUtil.percentOf(subtotal, SERVICE_FEE_PERCENT), SERVICE_FEE_CAP);

        BigDecimal grandTotal = MoneyUtil.atLeastZero(
                MoneyUtil.add(
                        MoneyUtil.add(MoneyUtil.subtract(subtotal, discount), deliveryFee),
                        serviceFee));

        return new CartTotals(subtotal, discount, deliveryFee, serviceFee, grandTotal,
                couponCode, coupon.message(), cart.getTotalQuantity());
    }

    /**
     * Whether the cart meets the restaurant's minimum order value.
     *
     * @return {@code null} when the cart is fine, otherwise the message to show
     */
    public String minimumOrderShortfall(long customerId) {
        Cart cart = cartOf(customerId);
        if (cart.isEmpty()) {
            return null;
        }
        Restaurant restaurant = restaurantService.require(cart.getRestaurantId());
        BigDecimal subtotal = cart.getSubtotal();

        if (MoneyUtil.atLeast(subtotal, restaurant.getMinimumOrder())) {
            return null;
        }
        return "Add " + MoneyUtil.format(MoneyUtil.subtract(restaurant.getMinimumOrder(), subtotal))
                + " more to reach the " + MoneyUtil.format(restaurant.getMinimumOrder())
                + " minimum order at " + restaurant.getName() + ".";
    }

    /** Discards a customer's cart entirely, used after an order is placed. */
    public void discardCart(long customerId) {
        cartsByCustomer.remove(customerId);
    }

    /** Wipes every cart, used when the demo data is reset. */
    public void discardAllCarts() {
        cartsByCustomer.clear();
    }

    // =========================================================================
    // Guards
    // =========================================================================

    private static void requireOrderable(MenuItem item, Restaurant restaurant) {
        if (!restaurant.isApproved()) {
            throw new BusinessRuleException(
                    restaurant.getName() + " is not available on FoodExpress at the moment.");
        }
        if (!restaurant.isOpen()) {
            throw new BusinessRuleException(
                    restaurant.getName() + " is closed right now. Try again when they reopen.");
        }
        if (!item.isAvailable()) {
            throw new BusinessRuleException(
                    item.getName() + " is sold out at the moment.");
        }
    }
}
