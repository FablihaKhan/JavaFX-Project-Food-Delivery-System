package com.foodexpress.model.enums;

/** How a coupon reduces the amount payable. */
public enum CouponType {

    PERCENTAGE("Percentage off"),
    FIXED_AMOUNT("Fixed amount off"),
    FREE_DELIVERY("Free delivery");

    private final String label;

    CouponType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
