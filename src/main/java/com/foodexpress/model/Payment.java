package com.foodexpress.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.PaymentStatus;
import com.foodexpress.util.MoneyUtil;

/**
 * A simulated payment record.
 *
 * <p>No payment gateway is contacted and no card details are requested or stored anywhere in
 * the application. The transaction reference is a locally generated demo string.</p>
 */
public class Payment {

    private final long id;
    private final long orderId;
    private final PaymentMethod method;
    private final BigDecimal amount;
    private PaymentStatus status;
    private String transactionReference;
    private String failureReason;
    private LocalDateTime createdAt;
    private LocalDateTime settledAt;

    public Payment(long id, long orderId, PaymentMethod method, BigDecimal amount,
                   PaymentStatus status) {
        this.id = id;
        this.orderId = orderId;
        this.method = method;
        this.amount = MoneyUtil.normalize(amount);
        this.status = status;
        this.createdAt = LocalDateTime.now();
        this.failureReason = "";
    }

    public long getId() {
        return id;
    }

    public long getOrderId() {
        return orderId;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public void setStatus(PaymentStatus status) {
        this.status = status;
        if (status == PaymentStatus.PAID || status == PaymentStatus.REFUNDED) {
            this.settledAt = LocalDateTime.now();
        }
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason == null ? "" : failureReason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getSettledAt() {
        return settledAt;
    }

    public void setSettledAt(LocalDateTime settledAt) {
        this.settledAt = settledAt;
    }

    public boolean isPaid() {
        return status == PaymentStatus.PAID;
    }

    public boolean isFailed() {
        return status == PaymentStatus.FAILED;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Payment payment && payment.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return method + " " + MoneyUtil.format(amount) + " [" + status + "]";
    }

    /** Back-dates the payment; used only by {@code DemoDataLoader}. */
    public void backdate(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
