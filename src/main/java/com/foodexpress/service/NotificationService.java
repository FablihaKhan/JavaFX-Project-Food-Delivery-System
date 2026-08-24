package com.foodexpress.service;

import java.util.List;

import com.foodexpress.model.Notification;
import com.foodexpress.model.Order;
import com.foodexpress.model.enums.NotificationType;
import com.foodexpress.repository.NotificationRepository;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;

/**
 * Creates the in-app messages that follow an important change.
 *
 * <p>Nothing is emailed or pushed anywhere: a notification is a row in memory that the
 * recipient sees on their notifications screen during this run.</p>
 */
public class NotificationService {

    private final NotificationRepository notifications;
    private final RestaurantRepository restaurants;
    private final IdGenerator ids;

    public NotificationService(NotificationRepository notifications,
                               RestaurantRepository restaurants, IdGenerator ids) {
        this.notifications = notifications;
        this.restaurants = restaurants;
        this.ids = ids;
    }

    /** Sends one notification to one user. */
    public Notification notify(long userId, NotificationType type, String title, String message,
                               Long orderId) {
        return notifications.save(new Notification(ids.next(Sequence.NOTIFICATION), userId, type,
                title, message, orderId));
    }

    /** Notifies the customer who placed an order. */
    public void notifyCustomer(Order order, NotificationType type, String title, String message) {
        notify(order.getCustomerId(), type, title, message, order.getId());
    }

    /** Notifies the manager of the restaurant an order belongs to. */
    public void notifyRestaurant(Order order, NotificationType type, String title,
                                 String message) {
        restaurants.findById(order.getRestaurantId())
                .map(restaurant -> restaurant.getManagerId())
                .ifPresent(managerId -> notify(managerId, type, title, message, order.getId()));
    }

    /** Notifies the rider carrying an order, when one is assigned. */
    public void notifyRider(Order order, NotificationType type, String title, String message) {
        if (order.getRiderId() != null) {
            notify(order.getRiderId(), type, title, message, order.getId());
        }
    }

    // =========================================================================
    // Reading
    // =========================================================================

    public List<Notification> inboxOf(long userId) {
        return notifications.findByUserId(userId);
    }

    public List<Notification> unreadOf(long userId) {
        return notifications.findUnreadByUserId(userId);
    }

    public long unreadCount(long userId) {
        return notifications.countUnreadByUserId(userId);
    }

    public boolean markRead(long notificationId) {
        return notifications.markRead(notificationId);
    }

    /** @return how many notifications were marked read */
    public int markAllRead(long userId) {
        return notifications.markAllRead(userId);
    }
}
