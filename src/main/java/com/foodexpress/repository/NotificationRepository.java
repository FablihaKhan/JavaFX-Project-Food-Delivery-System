package com.foodexpress.repository;

import java.util.List;

import com.foodexpress.model.Notification;

import javafx.collections.ObservableList;

/** Storage contract for in-app notifications. */
public interface NotificationRepository extends CrudRepository<Notification> {

    /** One user's notifications, newest first. */
    List<Notification> findByUserId(long userId);

    List<Notification> findUnreadByUserId(long userId);

    long countUnreadByUserId(long userId);

    /** @return {@code true} when the notification existed and was marked read */
    boolean markRead(long notificationId);

    /** @return how many notifications were marked read */
    int markAllRead(long userId);

    ObservableList<Notification> observableNotifications();
}
