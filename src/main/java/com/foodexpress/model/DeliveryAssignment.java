package com.foodexpress.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

import com.foodexpress.util.MoneyUtil;

/**
 * The link between a rider and an order they are delivering.
 *
 * <p>Created by the admin's rider-assignment action. The rider then accepts it and drives the
 * order through pickup and delivery; the earning is credited when the order is delivered.</p>
 */
public class DeliveryAssignment {

    private final long id;
    private final long orderId;
    private final String orderNumber;
    private final long riderId;
    private final String restaurantName;
    private final String deliveryAddress;

    private LocalDateTime assignedAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime pickedUpAt;
    private LocalDateTime deliveredAt;

    private boolean accepted;
    private BigDecimal earning;

    public DeliveryAssignment(long id, long orderId, String orderNumber, long riderId,
                              String restaurantName, String deliveryAddress, BigDecimal earning) {
        this.id = id;
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.riderId = riderId;
        this.restaurantName = restaurantName;
        this.deliveryAddress = deliveryAddress;
        this.earning = MoneyUtil.normalize(earning);
        this.assignedAt = LocalDateTime.now();
        this.accepted = false;
    }

    public long getId() {
        return id;
    }

    public long getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public long getRiderId() {
        return riderId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public LocalDateTime getAcceptedAt() {
        return acceptedAt;
    }

    public LocalDateTime getPickedUpAt() {
        return pickedUpAt;
    }

    public void setPickedUpAt(LocalDateTime pickedUpAt) {
        this.pickedUpAt = pickedUpAt;
    }

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public void setDeliveredAt(LocalDateTime deliveredAt) {
        this.deliveredAt = deliveredAt;
    }

    public boolean isAccepted() {
        return accepted;
    }

    public void accept() {
        this.accepted = true;
        this.acceptedAt = LocalDateTime.now();
    }

    /** Back-dates the acceptance, used only when building historical demo data. */
    public void acceptAt(LocalDateTime when) {
        this.accepted = true;
        this.acceptedAt = when;
    }

    public boolean isCompleted() {
        return deliveredAt != null;
    }

    public BigDecimal getEarning() {
        return earning;
    }

    public void setEarning(BigDecimal earning) {
        this.earning = MoneyUtil.normalize(earning);
    }

    /** Wall-clock minutes from acceptance to delivery, or {@code -1} while in progress. */
    public long getDeliveryMinutes() {
        if (acceptedAt == null || deliveredAt == null) {
            return -1;
        }
        return Duration.between(acceptedAt, deliveredAt).toMinutes();
    }

    /** {@code true} when the given rider owns this assignment. */
    public boolean belongsTo(long candidateRiderId) {
        return riderId == candidateRiderId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof DeliveryAssignment assignment && assignment.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Assignment " + orderNumber + " -> rider " + riderId;
    }

    /** Back-dates the assignment; used only by {@code DemoDataLoader}. */
    public void backdate(LocalDateTime assignedAt) {
        this.assignedAt = assignedAt;
    }
}
