package com.foodexpress.repository.inmemory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.foodexpress.data.DemoDataStore;
import com.foodexpress.model.Notification;
import com.foodexpress.repository.NotificationRepository;

import javafx.collections.ObservableList;

/** In-memory notification storage backed by {@link DemoDataStore}. */
public class InMemoryNotificationRepository extends AbstractInMemoryRepository<Notification>
        implements NotificationRepository {

    private static final Comparator<Notification> NEWEST_FIRST =
            Comparator.comparing(Notification::getCreatedAt).reversed();

    private final DemoDataStore store;

    public InMemoryNotificationRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    protected Map<Long, Notification> entities() {
        return store.notifications();
    }

    @Override
    protected ObservableList<Notification> entityList() {
        return store.notificationList();
    }

    @Override
    protected long idOf(Notification notification) {
        return notification.getId();
    }

    @Override
    public List<Notification> findByUserId(long userId) {
        return filterSorted(n -> n.getUserId() == userId, NEWEST_FIRST);
    }

    @Override
    public List<Notification> findUnreadByUserId(long userId) {
        return filterSorted(n -> n.getUserId() == userId && !n.isRead(), NEWEST_FIRST);
    }

    @Override
    public long countUnreadByUserId(long userId) {
        return stream().filter(n -> n.getUserId() == userId && !n.isRead()).count();
    }

    @Override
    public boolean markRead(long notificationId) {
        Notification notification = store.notifications().get(notificationId);
        if (notification == null || notification.isRead()) {
            return false;
        }
        notification.markRead();
        refreshInList(notification);
        return true;
    }

    @Override
    public int markAllRead(long userId) {
        int marked = 0;
        for (Notification notification : findUnreadByUserId(userId)) {
            notification.markRead();
            refreshInList(notification);
            marked++;
        }
        return marked;
    }

    @Override
    public ObservableList<Notification> observableNotifications() {
        return store.notificationView();
    }

    /**
     * Re-sets the element in the observable list so bound screens repaint. The model object
     * is mutated in place, which an {@code ObservableList} cannot detect on its own.
     */
    private void refreshInList(Notification notification) {
        int index = store.notificationList().indexOf(notification);
        if (index >= 0) {
            store.notificationList().set(index, notification);
        }
    }
}
