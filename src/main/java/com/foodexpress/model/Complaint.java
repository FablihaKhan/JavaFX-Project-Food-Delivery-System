package com.foodexpress.model;

import java.time.LocalDateTime;
import java.util.Objects;

import com.foodexpress.model.enums.ComplaintStatus;

/**
 * A customer complaint about an order, handled from the admin dashboard.
 */
public class Complaint {

    private final long id;
    private final Long orderId;
    private final String orderNumber;
    private final long raisedByUserId;
    private final String raisedByName;
    private final String subject;
    private final String details;
    private ComplaintStatus status;
    private String resolutionNote;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;

    public Complaint(long id, Long orderId, String orderNumber, long raisedByUserId,
                     String raisedByName, String subject, String details) {
        this.id = id;
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.raisedByUserId = raisedByUserId;
        this.raisedByName = raisedByName;
        this.subject = subject;
        this.details = details;
        this.status = ComplaintStatus.OPEN;
        this.resolutionNote = "";
        this.createdAt = LocalDateTime.now();
    }

    public long getId() {
        return id;
    }

    public Long getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber == null ? "-" : orderNumber;
    }

    public long getRaisedByUserId() {
        return raisedByUserId;
    }

    public String getRaisedByName() {
        return raisedByName;
    }

    public String getSubject() {
        return subject;
    }

    public String getDetails() {
        return details;
    }

    public ComplaintStatus getStatus() {
        return status;
    }

    public void setStatus(ComplaintStatus status) {
        this.status = status;
        if (status == ComplaintStatus.RESOLVED || status == ComplaintStatus.DISMISSED) {
            this.resolvedAt = LocalDateTime.now();
        }
    }

    public String getResolutionNote() {
        return resolutionNote;
    }

    public void setResolutionNote(String resolutionNote) {
        this.resolutionNote = resolutionNote == null ? "" : resolutionNote;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public boolean isOpen() {
        return status == ComplaintStatus.OPEN || status == ComplaintStatus.IN_REVIEW;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Complaint complaint && complaint.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "#" + id + " " + subject + " [" + status + "]";
    }

    /** Back-dates the complaint; used only by {@code DemoDataLoader}. */
    public void backdate(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
