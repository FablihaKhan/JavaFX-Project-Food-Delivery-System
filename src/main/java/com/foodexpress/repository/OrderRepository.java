package com.foodexpress.repository;

import java.util.List;
import java.util.Optional;

import com.foodexpress.model.Order;
import com.foodexpress.model.enums.OrderStatus;

import javafx.collections.ObservableList;

/**
 * Storage contract for orders.
 *
 * <p>Every dashboard reads its orders through this one repository, which is why an order
 * placed by a customer appears in the manager, admin and rider screens immediately.</p>
 */
public interface OrderRepository extends CrudRepository<Order> {

    /** A customer's orders, newest first. */
    List<Order> findByCustomerId(long customerId);

    /** One restaurant's orders, newest first. */
    List<Order> findByRestaurantId(long restaurantId);

    /** Orders currently carried by a rider, newest first. */
    List<Order> findByRiderId(long riderId);

    List<Order> findByStatus(OrderStatus status);

    /** Orders in any status a restaurant still has to act on. */
    List<Order> findIncomingByRestaurantId(long restaurantId);

    /** The customer's orders that have not yet reached a terminal status. */
    List<Order> findActiveByCustomerId(long customerId);

    Optional<Order> findByOrderNumber(String orderNumber);

    ObservableList<Order> observableOrders();
}
