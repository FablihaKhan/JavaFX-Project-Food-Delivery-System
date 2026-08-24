package com.foodexpress.model.enums;

/** Simulated payment state. */
public enum PaymentStatus {

    PENDING("Pending"),
    PAID("Paid"),
    FAILED("Failed"),
    REFUNDED("Refunded");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String badgeStyleClass() {
        return switch (this) {
            case PENDING -> "badge-warn";
            case PAID -> "badge-success";
            case FAILED -> "badge-danger";
            case REFUNDED -> "badge-info";
        };
    }
}
