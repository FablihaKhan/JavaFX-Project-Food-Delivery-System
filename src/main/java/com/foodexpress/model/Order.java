package com.foodexpress.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.util.MoneyUtil;

/**
 * A placed order.
 *
 * <p>The status field is package-visible for mutation only through {@link #applyStatus}, which
 * {@code OrderService} calls after it has checked the transition table. Nothing else in the
 * application sets the status, which is what prevents status jumping.</p>
 *
 * <p>Totals are recorded as computed by {@code CheckoutService}; the order never recomputes
 * them from the UI.</p>
 */
public class Order {

    private final long id;
    private final String orderNumber;
    private final long customerId;
    private final String customerName;
    private final long restaurantId;
    private final String restaurantName;

    private final List<OrderItem> items = new ArrayList<>();
    private final List<OrderStatusHistory> statusHistory = new ArrayList<>();

    private OrderStatus status;

    // --- money (all BigDecimal) ------------------------------------------------
    private BigDecimal subtotal;
    private BigDecimal discount;
    private BigDecimal deliveryFee;
    private BigDecimal serviceFee;
    private BigDecimal grandTotal;
    private String appliedCouponCode;

    // --- delivery -------------------------------------------------------------
    private final String deliveryAddressLabel;
    private final String deliveryAddress;
    private final String deliveryPhone;
    private String deliveryNote;

    private Long riderId;
    private String riderName;

    // --- timestamps -----------------------------------------------------------
    private LocalDateTime placedAt;
    private LocalDateTime acceptedAt;
    private LocalDateTime readyAt;
    private LocalDateTime pickedUpAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime cancelledAt;
    private LocalDateTime estimatedDeliveryAt;

    private String cancellationReason;
    private Payment payment;

    public Order(long id, String orderNumber, long customerId, String customerName,
                 long restaurantId, String restaurantName, String deliveryAddressLabel,
                 String deliveryAddress, String deliveryPhone) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.customerId = customerId;
        this.customerName = customerName;
        this.restaurantId = restaurantId;
        this.restaurantName = restaurantName;
        this.deliveryAddressLabel = deliveryAddressLabel;
        this.deliveryAddress = deliveryAddress;
        this.deliveryPhone = deliveryPhone;
        this.deliveryNote = "";
        this.status = OrderStatus.PLACED;
        this.subtotal = MoneyUtil.ZERO;
        this.discount = MoneyUtil.ZERO;
        this.deliveryFee = MoneyUtil.ZERO;
        this.serviceFee = MoneyUtil.ZERO;
        this.grandTotal = MoneyUtil.ZERO;
        this.placedAt = LocalDateTime.now();
        this.cancellationReason = "";
    }

    // --- identity -------------------------------------------------------------

    public long getId() {
        return id;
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

    public long getRestaurantId() {
        return restaurantId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    // --- items ----------------------------------------------------------------

    /** Read-only view; lines are added only while the order is being built at checkout. */
    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public void addItem(OrderItem item) {
        items.add(item);
    }

    public int getTotalQuantity() {
        return items.stream().mapToInt(OrderItem::getQuantity).sum();
    }

    public int getDistinctItemCount() {
        return items.size();
    }

    /** Compact one-line summary, e.g. {@code "2 x Kacchi Biryani, 1 x Borhani"}. */
    public String getItemsSummary() {
        if (items.isEmpty()) {
            return "-";
        }
        StringBuilder builder = new StringBuilder();
        for (OrderItem item : items) {
            if (builder.length() > 0) {
                builder.append(", ");
            }
            builder.append(item.getQuantity()).append(" x ").append(item.getItemName());
        }
        return builder.toString();
    }

    // --- status ---------------------------------------------------------------

    public OrderStatus getStatus() {
        return status;
    }

    /**
     * Applies a already-validated status change and stamps the matching timestamp.
     *
     * <p>Only {@code OrderService} calls this, after checking {@link
     * OrderStatus#canTransitionTo}. The history entry is appended by the service in the same
     * operation.</p>
     */
    public void applyStatus(OrderStatus newStatus) {
        this.status = newStatus;
        LocalDateTime now = LocalDateTime.now();
        switch (newStatus) {
            case ACCEPTED -> acceptedAt = now;
            case READY_FOR_PICKUP -> readyAt = now;
            case PICKED_UP -> pickedUpAt = now;
            case DELIVERED -> deliveredAt = now;
            case CANCELLED, REJECTED -> cancelledAt = now;
            default -> { /* PLACED, PREPARING, RIDER_ASSIGNED and ON_THE_WAY need no stamp */ }
        }
    }

    /** Read-only view of the audit trail, oldest first. */
    public List<OrderStatusHistory> getStatusHistory() {
        return Collections.unmodifiableList(statusHistory);
    }

    public void addStatusHistory(OrderStatusHistory entry) {
        statusHistory.add(entry);
    }

    public Optional<OrderStatusHistory> findHistoryFor(OrderStatus target) {
        return statusHistory.stream().filter(h -> h.getStatus() == target).findFirst();
    }

    public boolean isActive() {
        return status.isActive();
    }

    public boolean isCancellableByCustomer() {
        return status.isCancellableByCustomer();
    }

    // --- money ----------------------------------------------------------------

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = MoneyUtil.normalize(subtotal);
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public void setDiscount(BigDecimal discount) {
        this.discount = MoneyUtil.normalize(discount);
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public void setDeliveryFee(BigDecimal deliveryFee) {
        this.deliveryFee = MoneyUtil.normalize(deliveryFee);
    }

    public BigDecimal getServiceFee() {
        return serviceFee;
    }

    public void setServiceFee(BigDecimal serviceFee) {
        this.serviceFee = MoneyUtil.normalize(serviceFee);
    }

    public BigDecimal getGrandTotal() {
        return grandTotal;
    }

    public void setGrandTotal(BigDecimal grandTotal) {
        this.grandTotal = MoneyUtil.normalize(grandTotal);
    }

    public String getAppliedCouponCode() {
        return appliedCouponCode;
    }

    public void setAppliedCouponCode(String appliedCouponCode) {
        this.appliedCouponCode = appliedCouponCode;
    }

    public boolean hasDiscount() {
        return MoneyUtil.isPositive(discount);
    }

    // --- delivery -------------------------------------------------------------

    public String getDeliveryAddressLabel() {
        return deliveryAddressLabel;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public String getDeliveryPhone() {
        return deliveryPhone;
    }

    public String getDeliveryNote() {
        return deliveryNote;
    }

    public void setDeliveryNote(String deliveryNote) {
        this.deliveryNote = deliveryNote == null ? "" : deliveryNote;
    }

    public Long getRiderId() {
        return riderId;
    }

    public String getRiderName() {
        return riderName;
    }

    public void assignRider(long riderId, String riderName) {
        this.riderId = riderId;
        this.riderName = riderName;
    }

    public boolean hasRider() {
        return riderId != null;
    }

    /** {@code true} when the given rider is the one carrying this order. */
    public boolean isCarriedBy(long candidateRiderId) {
        return riderId != null && riderId == candidateRiderId;
    }

    // --- timestamps -----------------------------------------------------------

    public LocalDateTime getPlacedAt() {
        return placedAt;
    }

    /**
     * Rewrites the timeline of a historical order.
     *
     * <p>Used only by {@code DemoDataLoader} so the seeded orders look like they happened over
     * the past days rather than all at application start. Passing {@code null} leaves a stamp
     * unset, which is correct for an order that never reached that stage. Nothing in the
     * service layer calls this.</p>
     */
    public void backdate(LocalDateTime placedAt, LocalDateTime acceptedAt, LocalDateTime readyAt,
                         LocalDateTime pickedUpAt, LocalDateTime deliveredAt) {
        this.placedAt = placedAt == null ? this.placedAt : placedAt;
        this.acceptedAt = acceptedAt;
        this.readyAt = readyAt;
        this.pickedUpAt = pickedUpAt;
        this.deliveredAt = deliveredAt;
    }

    /** Demo-data companion to {@link #backdate} for an order that ended early. */
    public void backdateCancellation(LocalDateTime cancelledAt) {
        this.cancelledAt = cancelledAt;
    }

    public LocalDateTime getAcceptedAt() {
        return acceptedAt;
    }

    public LocalDateTime getReadyAt() {
        return readyAt;
    }

    public LocalDateTime getPickedUpAt() {
        return pickedUpAt;
    }

    public LocalDateTime getDeliveredAt() {
        return deliveredAt;
    }

    public LocalDateTime getCancelledAt() {
        return cancelledAt;
    }

    public LocalDateTime getEstimatedDeliveryAt() {
        return estimatedDeliveryAt;
    }

    public void setEstimatedDeliveryAt(LocalDateTime estimatedDeliveryAt) {
        this.estimatedDeliveryAt = estimatedDeliveryAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason == null ? "" : cancellationReason;
    }

    // --- payment --------------------------------------------------------------

    public Payment getPayment() {
        return payment;
    }

    public void setPayment(Payment payment) {
        this.payment = payment;
    }

    // --- object contract ------------------------------------------------------

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Order order && order.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return orderNumber + " [" + status + "] " + MoneyUtil.format(grandTotal);
    }
}
