package com.foodexpress.model.enums;

/** Handling state of a customer complaint. */
public enum ComplaintStatus {

    OPEN("Open"),
    IN_REVIEW("In review"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed");

    private final String label;

    ComplaintStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String badgeStyleClass() {
        return switch (this) {
            case OPEN -> "badge-danger";
            case IN_REVIEW -> "badge-warn";
            case RESOLVED -> "badge-success";
            case DISMISSED -> "badge-neutral";
        };
    }
}
