package com.foodexpress.model.enums;

/** Admin moderation state of a restaurant. Only approved restaurants are visible to customers. */
public enum RestaurantApprovalStatus {

    PENDING("Pending review"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    private final String label;

    RestaurantApprovalStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
