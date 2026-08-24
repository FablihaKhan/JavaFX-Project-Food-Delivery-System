package com.foodexpress.repository.inmemory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.foodexpress.data.DemoDataStore;
import com.foodexpress.model.Order;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.repository.OrderRepository;

import javafx.collections.ObservableList;

/**
 * In-memory order storage backed by {@link DemoDataStore}.
 *
 * <p>This is the shared collection behind the customer, restaurant, admin and rider screens,
 * which is why an order placed in one dashboard shows up in the others immediately.</p>
 */
public class InMemoryOrderRepository extends AbstractInMemoryRepository<Order>
        implements OrderRepository {

    /** Newest first, the order every list screen uses. */
    private static final Comparator<Order> NEWEST_FIRST =
            Comparator.comparing(Order::getPlacedAt).reversed();

    private final DemoDataStore store;

    public InMemoryOrderRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    protected Map<Long, Order> entities() {
        return store.orders();
    }

    @Override
    protected ObservableList<Order> entityList() {
        return store.orderList();
    }

    @Override
    protected long idOf(Order order) {
        return order.getId();
    }

    @Override
    public List<Order> findByCustomerId(long customerId) {
        return filterSorted(order -> order.getCustomerId() == customerId, NEWEST_FIRST);
    }

    @Override
    public List<Order> findByRestaurantId(long restaurantId) {
        return filterSorted(order -> order.getRestaurantId() == restaurantId, NEWEST_FIRST);
    }

    @Override
    public List<Order> findByRiderId(long riderId) {
        return filterSorted(order -> order.isCarriedBy(riderId), NEWEST_FIRST);
    }

    @Override
    public List<Order> findByStatus(OrderStatus status) {
        return filterSorted(order -> order.getStatus() == status, NEWEST_FIRST);
    }

    @Override
    public List<Order> findIncomingByRestaurantId(long restaurantId) {
        return filterSorted(
                order -> order.getRestaurantId() == restaurantId && order.getStatus().isActive(),
                NEWEST_FIRST);
    }

    @Override
    public List<Order> findActiveByCustomerId(long customerId) {
        return filterSorted(
                order -> order.getCustomerId() == customerId && order.getStatus().isActive(),
                NEWEST_FIRST);
    }

    @Override
    public Optional<Order> findByOrderNumber(String orderNumber) {
        if (orderNumber == null) {
            return Optional.empty();
        }
        String needle = orderNumber.trim();
        return stream().filter(order -> needle.equalsIgnoreCase(order.getOrderNumber())).findFirst();
    }

    @Override
    public List<Order> findAll() {
        return stream().sorted(NEWEST_FIRST).toList();
    }

    @Override
    public ObservableList<Order> observableOrders() {
        return store.orderView();
    }
}
