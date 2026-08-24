package com.foodexpress.model;

import java.time.LocalDateTime;
import java.util.Objects;

import com.foodexpress.model.enums.ReviewTarget;

/**
 * A customer's star rating and comment about a delivered order.
 *
 * <p>An order accepts at most one review per {@link ReviewTarget}: one about the restaurant
 * and one about the rider. {@code ReviewService} enforces both that rule and the requirement
 * that the order is delivered and belongs to the reviewer.</p>
 */
public class Review {

    private final long id;
    private final long orderId;
    private final String orderNumber;
    private final long customerId;
    private final String customerName;
    private final ReviewTarget target;

    /** Restaurant id for a restaurant review, rider id for a rider review. */
    private final long targetId;

    private int rating;
    private String comment;
    private LocalDateTime createdAt;

    public Review(long id, long orderId, String orderNumber, long customerId, String customerName,
                  ReviewTarget target, long targetId, int rating, String comment) {
        this.id = id;
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.customerId = customerId;
        this.customerName = customerName;
        this.target = target;
        this.targetId = targetId;
        this.rating = rating;
        this.comment = comment == null ? "" : comment.trim();
        this.createdAt = LocalDateTime.now();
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

    public long getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public ReviewTarget getTarget() {
        return target;
    }

    public long getTargetId() {
        return targetId;
    }

    public int getRating() {
        return rating;
    }

    public void setRating(int rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment == null ? "" : comment.trim();
    }

    public boolean hasComment() {
        return !comment.isBlank();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** Star rendering used in review lists, e.g. {@code "★★★★☆"}. */
    public String getStars() {
        return "★".repeat(Math.max(0, rating)) + "☆".repeat(Math.max(0, 5 - rating));
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Review review && review.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return target + " review " + rating + "/5 for order " + orderNumber;
    }

    /** Back-dates the review; used only by {@code DemoDataLoader}. */
    public void backdate(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
