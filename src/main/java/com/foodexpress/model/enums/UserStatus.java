package com.foodexpress.model.enums;

/** Account state controlled by the admin. A blocked account cannot sign in. */
public enum UserStatus {

    ACTIVE("Active"),
    BLOCKED("Blocked");

    private final String label;

    UserStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean canSignIn() {
        return this == ACTIVE;
    }
}
