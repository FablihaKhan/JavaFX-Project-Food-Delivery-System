package com.foodexpress.model;

import java.math.BigDecimal;
import java.util.Objects;

import com.foodexpress.util.MoneyUtil;

/**
 * One line in a customer's cart.
 *
 * <p>The unit price is captured when the item is added so the total shown to the customer
 * cannot change under them mid-session if the manager edits the menu. The definitive snapshot
 * for history purposes is taken again in {@link OrderItem} at checkout.</p>
 */
public class CartItem {

    private final long menuItemId;
    private final long restaurantId;
    private final String itemName;
    private final BigDecimal unitPrice;
    private final String glyph;
    private int quantity;
    private String specialInstructions;

    public CartItem(MenuItem menuItem, int quantity) {
        this.menuItemId = menuItem.getId();
        this.restaurantId = menuItem.getRestaurantId();
        this.itemName = menuItem.getName();
        this.unitPrice = menuItem.getPrice();
        this.glyph = menuItem.getGlyph();
        this.quantity = Math.max(1, quantity);
        this.specialInstructions = "";
    }

    public long getMenuItemId() {
        return menuItemId;
    }

    public long getRestaurantId() {
        return restaurantId;
    }

    public String getItemName() {
        return itemName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public String getGlyph() {
        return glyph;
    }

    public int getQuantity() {
        return quantity;
    }

    /** Quantity is clamped to at least 1; removal is a separate cart operation. */
    public void setQuantity(int quantity) {
        this.quantity = Math.max(1, quantity);
    }

    public void increaseQuantity(int by) {
        setQuantity(this.quantity + by);
    }

    public String getSpecialInstructions() {
        return specialInstructions;
    }

    public void setSpecialInstructions(String specialInstructions) {
        this.specialInstructions = specialInstructions == null ? "" : specialInstructions.trim();
    }

    public boolean hasSpecialInstructions() {
        return !specialInstructions.isBlank();
    }

    /** Line total: unit price multiplied by quantity, at the money scale. */
    public BigDecimal getLineTotal() {
        return MoneyUtil.multiply(unitPrice, quantity);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof CartItem item && item.menuItemId == this.menuItemId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(menuItemId);
    }

    @Override
    public String toString() {
        return quantity + " x " + itemName;
    }
}
