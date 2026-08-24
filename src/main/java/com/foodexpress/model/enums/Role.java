package com.foodexpress.model.enums;

/** The four application roles. */
public enum Role {

    CUSTOMER("Customer"),
    RESTAURANT_MANAGER("Restaurant manager"),
    RIDER("Rider"),
    ADMIN("Administrator");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
