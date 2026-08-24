package com.foodexpress.model.enums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Lifecycle of an order.
 *
 * <p>The enum owns the transition table itself, so there is exactly one definition of what a
 * legal status change is. {@code OrderService} is the only caller that uses it to mutate an
 * order, which is what makes status jumping impossible from any screen.</p>
 */
public enum OrderStatus {

    PLACED("Placed", "Order sent to the restaurant"),
    ACCEPTED("Accepted", "The restaurant accepted the order"),
    REJECTED("Rejected", "The restaurant rejected the order"),
    PREPARING("Preparing", "The kitchen is preparing the food"),
    READY_FOR_PICKUP("Ready for pickup", "Waiting for a rider"),
    RIDER_ASSIGNED("Rider assigned", "A rider is heading to the restaurant"),
    PICKED_UP("Picked up", "The rider collected the order"),
    ON_THE_WAY("On the way", "The rider is on the way to you"),
    DELIVERED("Delivered", "The order was delivered"),
    CANCELLED("Cancelled", "The order was cancelled");

    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = buildTransitions();

    private final String label;
    private final String description;

    OrderStatus(String label, String description) {
        this.label = label;
        this.description = description;
    }

    private static Map<OrderStatus, Set<OrderStatus>> buildTransitions() {
        Map<OrderStatus, Set<OrderStatus>> map = new EnumMap<>(OrderStatus.class);
        map.put(PLACED, EnumSet.of(ACCEPTED, REJECTED, CANCELLED));
        map.put(ACCEPTED, EnumSet.of(PREPARING, CANCELLED));
        map.put(PREPARING, EnumSet.of(READY_FOR_PICKUP));
        map.put(READY_FOR_PICKUP, EnumSet.of(RIDER_ASSIGNED));
        map.put(RIDER_ASSIGNED, EnumSet.of(PICKED_UP));
        map.put(PICKED_UP, EnumSet.of(ON_THE_WAY));
        map.put(ON_THE_WAY, EnumSet.of(DELIVERED));
        map.put(DELIVERED, EnumSet.noneOf(OrderStatus.class));
        map.put(REJECTED, EnumSet.noneOf(OrderStatus.class));
        map.put(CANCELLED, EnumSet.noneOf(OrderStatus.class));
        return Collections.unmodifiableMap(map);
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    /** The statuses this one may move to; empty for a terminal status. */
    public Set<OrderStatus> allowedNext() {
        return Collections.unmodifiableSet(TRANSITIONS.get(this));
    }

    /** {@code true} when {@code target} is a legal next status for this one. */
    public boolean canTransitionTo(OrderStatus target) {
        return target != null && TRANSITIONS.get(this).contains(target);
    }

    /** A terminal status can never change again. */
    public boolean isTerminal() {
        return TRANSITIONS.get(this).isEmpty();
    }

    /** {@code true} while the order is still moving towards delivery. */
    public boolean isActive() {
        return !isTerminal();
    }

    /** The customer may cancel only before the kitchen starts cooking. */
    public boolean isCancellableByCustomer() {
        return this == PLACED || this == ACCEPTED;
    }

    /** {@code true} once a rider is involved with the order. */
    public boolean isRiderStage() {
        return this == RIDER_ASSIGNED || this == PICKED_UP || this == ON_THE_WAY;
    }

    /** Order of the steps shown on the customer's tracking timeline. */
    public static OrderStatus[] trackingSequence() {
        return new OrderStatus[]{
                PLACED, ACCEPTED, PREPARING, READY_FOR_PICKUP,
                RIDER_ASSIGNED, PICKED_UP, ON_THE_WAY, DELIVERED
        };
    }

    /** CSS badge class used to colour this status consistently across every screen. */
    public String badgeStyleClass() {
        return switch (this) {
            case PLACED -> "badge-info";
            case ACCEPTED, PREPARING -> "badge-warn";
            case READY_FOR_PICKUP, RIDER_ASSIGNED -> "badge-purple";
            case PICKED_UP, ON_THE_WAY -> "badge-brand";
            case DELIVERED -> "badge-success";
            case REJECTED, CANCELLED -> "badge-danger";
        };
    }
}
