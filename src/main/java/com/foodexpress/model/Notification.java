package com.foodexpress.model;

import java.time.LocalDateTime;
import java.util.Objects;

import com.foodexpress.model.enums.NotificationType;

/**
 * An in-app message for one user.
 *
 * <p>Notifications are produced by the service layer after the status changes that matter to
 * a customer, a restaurant manager or a rider. Nothing is emailed or pushed anywhere.</p>
 */
public class Notification {

    private final long id;
    private final long userId;
    private final NotificationType type;
    private final String title;
    private final String message;
    private final Long orderId;
    private LocalDateTime createdAt;
    private boolean read;

    public Notification(long id, long userId, NotificationType type, String title,
                        String message, Long orderId) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.title = title;
        this.message = message;
        this.orderId = orderId;
        this.createdAt = LocalDateTime.now();
        this.read = false;
    }

    public long getId() {
        return id;
    }

    public long getUserId() {
        return userId;
    }

    public NotificationType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public Long getOrderId() {
        return orderId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public void markRead() {
        this.read = true;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Notification notification && notification.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return title + (read ? " (read)" : " (unread)");
    }

    /** Back-dates the notification so seeded data reads as "2 hours ago"; used only by {@code DemoDataLoader}. */
    public void backdate(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
