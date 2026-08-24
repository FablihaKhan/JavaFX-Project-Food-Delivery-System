package com.foodexpress.model;

import java.math.BigDecimal;

import com.foodexpress.util.MoneyUtil;

/**
 * One immutable line of a placed order.
 *
 * <p>Every field is final: the item name and unit price are snapshots taken at checkout, so a
 * later rename or price change on the menu can never rewrite what the customer was charged.</p>
 */
public final class OrderItem {

    private final long id;
    private final long menuItemId;
    private final String itemName;
    private final BigDecimal unitPrice;
    private final int quantity;
    private final String specialInstructions;
    private final String glyph;

    public OrderItem(long id, long menuItemId, String itemName, BigDecimal unitPrice,
                     int quantity, String specialInstructions, String glyph) {
        this.id = id;
        this.menuItemId = menuItemId;
        this.itemName = itemName;
        this.unitPrice = MoneyUtil.normalize(unitPrice);
        this.quantity = Math.max(1, quantity);
        this.specialInstructions = specialInstructions == null ? "" : specialInstructions;
        this.glyph = glyph == null ? "🍽" : glyph;
    }

    /** Builds an order line from a cart line, copying the name and price. */
    public static OrderItem fromCartItem(long id, CartItem cartItem) {
        return new OrderItem(id, cartItem.getMenuItemId(), cartItem.getItemName(),
                cartItem.getUnitPrice(), cartItem.getQuantity(),
                cartItem.getSpecialInstructions(), cartItem.getGlyph());
    }

    public long getId() {
        return id;
    }

    public long getMenuItemId() {
        return menuItemId;
    }

    public String getItemName() {
        return itemName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getSpecialInstructions() {
        return specialInstructions;
    }

    public boolean hasSpecialInstructions() {
        return !specialInstructions.isBlank();
    }

    public String getGlyph() {
        return glyph;
    }

    public BigDecimal getLineTotal() {
        return MoneyUtil.multiply(unitPrice, quantity);
    }

    public String getQuantityLabel() {
        return quantity + " x " + MoneyUtil.format(unitPrice);
    }

    @Override
    public String toString() {
        return quantity + " x " + itemName + " = " + MoneyUtil.format(getLineTotal());
    }
}
