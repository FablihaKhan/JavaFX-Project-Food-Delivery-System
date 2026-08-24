package com.foodexpress.model.enums;

/** Category of an in-app notification, used for its icon and colour. */
public enum NotificationType {

    ORDER_UPDATE("Order update", "📦"),
    PAYMENT("Payment", "💳"),
    DELIVERY("Delivery", "🛵"),
    PROMOTION("Promotion", "🎁"),
    ACCOUNT("Account", "👤"),
    SYSTEM("System", "🔔");

    private final String label;
    private final String glyph;

    NotificationType(String label, String glyph) {
        this.label = label;
        this.glyph = glyph;
    }

    public String getLabel() {
        return label;
    }

    public String getGlyph() {
        return glyph;
    }
}
