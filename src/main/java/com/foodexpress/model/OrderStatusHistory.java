package com.foodexpress.model;

import java.time.LocalDateTime;

import com.foodexpress.model.enums.OrderStatus;

/**
 * One append-only entry in an order's audit trail.
 *
 * <p>Exactly one of these is created by every status change, without exception, which is what
 * makes the customer's tracking timeline and the admin's order monitor trustworthy.</p>
 */
public final class OrderStatusHistory {

    private final long id;
    private final long orderId;
    private final OrderStatus status;
    private final LocalDateTime changedAt;
    private final Long changedByUserId;
    private final String note;

    public OrderStatusHistory(long id, long orderId, OrderStatus status,
                              LocalDateTime changedAt, Long changedByUserId, String note) {
        this.id = id;
        this.orderId = orderId;
        this.status = status;
        this.changedAt = changedAt == null ? LocalDateTime.now() : changedAt;
        this.changedByUserId = changedByUserId;
        this.note = note == null ? "" : note;
    }

    public long getId() {
        return id;
    }

    public long getOrderId() {
        return orderId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }

    public Long getChangedByUserId() {
        return changedByUserId;
    }

    public String getNote() {
        return note;
    }

    public boolean hasNote() {
        return !note.isBlank();
    }

    @Override
    public String toString() {
        return status + " at " + changedAt;
    }
}
