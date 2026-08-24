package com.foodexpress.model.enums;

/** What a review is about. An order accepts at most one review of each target. */
public enum ReviewTarget {

    RESTAURANT("Restaurant"),
    RIDER("Rider");

    private final String label;

    ReviewTarget(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
