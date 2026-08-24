package com.foodexpress.model.enums;

/** Admin moderation state of a rider. Only approved riders can be assigned deliveries. */
public enum RiderApprovalStatus {

    PENDING("Pending approval"),
    APPROVED("Approved"),
    SUSPENDED("Suspended");

    private final String label;

    RiderApprovalStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean canDeliver() {
        return this == APPROVED;
    }
}
