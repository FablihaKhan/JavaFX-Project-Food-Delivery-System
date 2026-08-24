package com.foodexpress.model;

import java.math.BigDecimal;
import java.util.Optional;

import com.foodexpress.util.MoneyUtil;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * A customer's live cart.
 *
 * <p>The cart enforces the structural half of the single-restaurant rule: it remembers which
 * restaurant its items belong to and reports a conflict. The dialog and the decision to clear
 * belong to {@code CartService} and the cart screen, not here.</p>
 *
 * <p>Items live in an {@link ObservableList} so the cart badge and cart screen react to every
 * change without an explicit refresh call.</p>
 */
public class Cart {

    private final long customerId;
    private final ObservableList<CartItem> items = FXCollections.observableArrayList();
    private Long restaurantId;
    private String restaurantName;
    private String appliedCouponCode;

    public Cart(long customerId) {
        this.customerId = customerId;
    }

    public long getCustomerId() {
        return customerId;
    }

    /** Live list, bound directly by the cart screen. */
    public ObservableList<CartItem> getItems() {
        return items;
    }

    public Long getRestaurantId() {
        return restaurantId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public String getAppliedCouponCode() {
        return appliedCouponCode;
    }

    public void setAppliedCouponCode(String appliedCouponCode) {
        this.appliedCouponCode = appliedCouponCode;
    }

    public void clearCoupon() {
        this.appliedCouponCode = null;
    }

    public boolean hasCoupon() {
        return appliedCouponCode != null && !appliedCouponCode.isBlank();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    /** Number of individual units in the cart, used for the sidebar badge. */
    public int getTotalQuantity() {
        return items.stream().mapToInt(CartItem::getQuantity).sum();
    }

    public int getDistinctItemCount() {
        return items.size();
    }

    /**
     * {@code true} when the cart already holds food from a different restaurant, which is the
     * condition that triggers the "clear your cart?" dialog.
     */
    public boolean conflictsWith(long candidateRestaurantId) {
        return restaurantId != null && !items.isEmpty() && restaurantId != candidateRestaurantId;
    }

    public Optional<CartItem> findItem(long menuItemId) {
        return items.stream().filter(item -> item.getMenuItemId() == menuItemId).findFirst();
    }

    /**
     * Adds an item, merging with an existing line for the same dish. The caller is responsible
     * for having resolved any cross-restaurant conflict first.
     */
    public void addItem(MenuItem menuItem, int quantity) {
        bindRestaurant(menuItem.getRestaurantId(), null);
        Optional<CartItem> existing = findItem(menuItem.getId());
        if (existing.isPresent()) {
            existing.get().increaseQuantity(quantity);
            // Replace the element so the ObservableList notifies its listeners of the change.
            items.set(items.indexOf(existing.get()), existing.get());
        } else {
            items.add(new CartItem(menuItem, quantity));
        }
    }

    /** Records which restaurant the cart is bound to; the name is for display only. */
    public void bindRestaurant(long restaurantId, String restaurantName) {
        this.restaurantId = restaurantId;
        if (restaurantName != null) {
            this.restaurantName = restaurantName;
        }
    }

    public void setRestaurantName(String restaurantName) {
        this.restaurantName = restaurantName;
    }

    public boolean removeItem(long menuItemId) {
        boolean removed = items.removeIf(item -> item.getMenuItemId() == menuItemId);
        if (items.isEmpty()) {
            restaurantId = null;
            restaurantName = null;
            clearCoupon();
        }
        return removed;
    }

    /** Empties the cart completely, including the restaurant binding and any coupon. */
    public void clear() {
        items.clear();
        restaurantId = null;
        restaurantName = null;
        clearCoupon();
    }

    /**
     * Sum of the line totals. Fees, discounts and the grand total are not computed here: they
     * are the responsibility of {@code CartService} so no UI-supplied figure is ever trusted.
     */
    public BigDecimal getSubtotal() {
        BigDecimal subtotal = MoneyUtil.ZERO;
        for (CartItem item : items) {
            subtotal = MoneyUtil.add(subtotal, item.getLineTotal());
        }
        return subtotal;
    }

    @Override
    public String toString() {
        return "Cart{customer=" + customerId + ", items=" + items.size()
                + ", restaurant=" + restaurantId + '}';
    }
}
