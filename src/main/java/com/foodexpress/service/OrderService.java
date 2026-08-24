package com.foodexpress.service;

import java.time.LocalDateTime;
import java.util.List;

import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderStatusHistory;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.NotificationType;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentStatus;
import com.foodexpress.model.enums.Role;
import com.foodexpress.repository.OrderRepository;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The only place an order's status ever changes.
 *
 * <p>Every transition is checked against {@link OrderStatus#canTransitionTo}, so status jumping
 * is impossible from any screen. Every accepted change appends exactly one
 * {@link OrderStatusHistory} entry and notifies whoever needs to know.</p>
 */
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final NotificationService notificationService;
    private final IdGenerator ids;

    public OrderService(OrderRepository orders, RestaurantRepository restaurants,
                        NotificationService notificationService, IdGenerator ids) {
        this.orders = orders;
        this.restaurants = restaurants;
        this.notificationService = notificationService;
        this.ids = ids;
    }

    // =========================================================================
    // Reading
    // =========================================================================

    public Order require(long orderId) {
        return orders.findById(orderId).orElseThrow(
                () -> new NotFoundException("That order could not be found."));
    }

    public List<Order> historyOf(long customerId) {
        return orders.findByCustomerId(customerId);
    }

    public List<Order> activeOrdersOf(long customerId) {
        return orders.findActiveByCustomerId(customerId);
    }

    public List<Order> ordersOfRestaurant(long restaurantId) {
        return orders.findByRestaurantId(restaurantId);
    }

    /** Orders a restaurant still has to act on, oldest waiting first. */
    public List<Order> incomingOrders(long restaurantId) {
        return orders.findByRestaurantId(restaurantId).stream()
                .filter(order -> order.getStatus().isActive())
                .toList();
    }

    public List<Order> ordersOfRider(long riderId) {
        return orders.findByRiderId(riderId);
    }

    public List<Order> allOrders() {
        return orders.findAll();
    }

    public List<Order> byStatus(OrderStatus status) {
        return orders.findByStatus(status);
    }

    /** Orders waiting for the admin to assign a rider. */
    public List<Order> awaitingRider() {
        return orders.findByStatus(OrderStatus.READY_FOR_PICKUP);
    }

    // =========================================================================
    // The status machine
    // =========================================================================

    /**
     * Moves an order to a new status.
     *
     * <p>This is the single mutator of {@code Order.status} in the whole application. It
     * refuses any transition that is not in the table on {@link OrderStatus}, records the
     * change in the order's history, and emits the notifications that matter.</p>
     *
     * @param actor the user performing the change, checked for entitlement
     * @param note  what to record in the history entry
     */
    public Order changeStatus(long orderId, OrderStatus target, User actor, String note) {
        Order order = require(orderId);
        OrderStatus current = order.getStatus();

        if (current == target) {
            throw new BusinessRuleException(
                    "This order is already " + target.getLabel().toLowerCase() + ".");
        }
        if (!current.canTransitionTo(target)) {
            throw new BusinessRuleException(
                    "An order that is " + current.getLabel().toLowerCase()
                            + " cannot be moved to " + target.getLabel().toLowerCase() + ".");
        }
        requireEntitled(order, target, actor);

        order.applyStatus(target);
        order.addStatusHistory(new OrderStatusHistory(ids.next(Sequence.ORDER_STATUS_HISTORY),
                order.getId(), target, LocalDateTime.now(), actor == null ? null : actor.getId(),
                note == null || note.isBlank() ? target.getDescription() : note));

        settlePaymentIfDelivered(order, target);
        orders.save(order);

        announce(order, target);
        log.debug("Order {} moved {} -> {}", order.getOrderNumber(), current, target);
        return order;
    }

    /**
     * Checks the actor is allowed to make this particular transition.
     *
     * <p>An admin may make any legal transition; everyone else is limited to the part of the
     * lifecycle they own.</p>
     */
    private void requireEntitled(Order order, OrderStatus target, User actor) {
        if (actor == null || actor.getRole() == Role.ADMIN) {
            return;
        }

        switch (actor.getRole()) {
            case CUSTOMER -> {
                if (order.getCustomerId() != actor.getId()) {
                    throw new BusinessRuleException("This is not your order.");
                }
                if (target != OrderStatus.CANCELLED) {
                    throw new BusinessRuleException(
                            "A customer can only cancel an order, not change it to "
                                    + target.getLabel().toLowerCase() + ".");
                }
            }
            case RESTAURANT_MANAGER -> {
                Restaurant restaurant = restaurants.findById(order.getRestaurantId())
                        .orElseThrow(() -> new NotFoundException(
                                "The restaurant for this order no longer exists."));
                if (restaurant.getManagerId() == null
                        || restaurant.getManagerId() != actor.getId()) {
                    throw new BusinessRuleException(
                            "This order belongs to another restaurant.");
                }
                if (!isRestaurantTransition(target)) {
                    throw new BusinessRuleException(
                            "A restaurant cannot move an order to "
                                    + target.getLabel().toLowerCase() + ".");
                }
            }
            case RIDER -> {
                if (!order.isCarriedBy(actor.getId())) {
                    throw new BusinessRuleException(
                            "This delivery is assigned to another rider.");
                }
                if (!isRiderTransition(target)) {
                    throw new BusinessRuleException(
                            "A rider cannot move an order to "
                                    + target.getLabel().toLowerCase() + ".");
                }
            }
            default -> throw new BusinessRuleException(
                    "This role cannot change the status of an order.");
        }
    }

    private static boolean isRestaurantTransition(OrderStatus target) {
        return target == OrderStatus.ACCEPTED
                || target == OrderStatus.REJECTED
                || target == OrderStatus.PREPARING
                || target == OrderStatus.READY_FOR_PICKUP;
    }

    private static boolean isRiderTransition(OrderStatus target) {
        return target == OrderStatus.PICKED_UP
                || target == OrderStatus.ON_THE_WAY
                || target == OrderStatus.DELIVERED;
    }

    /** Cash on delivery becomes PAID exactly when the rider completes the delivery. */
    private static void settlePaymentIfDelivered(Order order, OrderStatus target) {
        if (target != OrderStatus.DELIVERED || order.getPayment() == null) {
            return;
        }
        if (order.getPayment().getMethod().isPaidOnDelivery()) {
            order.getPayment().setStatus(PaymentStatus.PAID);
        }
    }

    // =========================================================================
    // Role-facing operations
    // =========================================================================

    /** Restaurant accepts an order. */
    public Order accept(long orderId, User manager) {
        return changeStatus(orderId, OrderStatus.ACCEPTED, manager,
                "Order accepted by the restaurant.");
    }

    /** Restaurant rejects an order, with a reason the customer sees. */
    public Order reject(long orderId, User manager, String reason) {
        Order order = require(orderId);
        order.setCancellationReason(reason);
        return changeStatus(orderId, OrderStatus.REJECTED, manager,
                reason == null || reason.isBlank()
                        ? "Rejected by the restaurant." : "Rejected: " + reason);
    }

    public Order startPreparing(long orderId, User manager) {
        return changeStatus(orderId, OrderStatus.PREPARING, manager,
                "The kitchen started preparing the food.");
    }

    public Order markReadyForPickup(long orderId, User manager) {
        return changeStatus(orderId, OrderStatus.READY_FOR_PICKUP, manager,
                "Food is packed and ready for a rider.");
    }

    /**
     * Customer cancels an order.
     *
     * <p>Only allowed while the order is {@code PLACED} or {@code ACCEPTED}; the status table
     * enforces that, and the message here explains it in the customer's terms.</p>
     */
    public Order cancel(long orderId, User customer, String reason) {
        Order order = require(orderId);
        if (!order.getStatus().isCancellableByCustomer()) {
            throw new BusinessRuleException(
                    "This order is already " + order.getStatus().getLabel().toLowerCase()
                            + " and can no longer be cancelled. Please contact support.");
        }
        order.setCancellationReason(reason);
        return changeStatus(orderId, OrderStatus.CANCELLED, customer,
                reason == null || reason.isBlank()
                        ? "Cancelled by the customer." : "Cancelled: " + reason);
    }

    // =========================================================================
    // Notifications
    // =========================================================================

    /** Tells whoever cares that the order moved on. */
    private void announce(Order order, OrderStatus target) {
        String number = order.getOrderNumber();

        switch (target) {
            case ACCEPTED -> notificationService.notifyCustomer(order,
                    NotificationType.ORDER_UPDATE, "Order accepted",
                    order.getRestaurantName() + " accepted order " + number
                            + " and will start preparing it shortly.");

            case REJECTED -> notificationService.notifyCustomer(order,
                    NotificationType.ORDER_UPDATE, "Order rejected",
                    order.getRestaurantName() + " could not take order " + number + ". "
                            + order.getCancellationReason());

            case PREPARING -> notificationService.notifyCustomer(order,
                    NotificationType.ORDER_UPDATE, "Your food is being prepared",
                    "The kitchen has started on order " + number + ".");

            case READY_FOR_PICKUP -> notificationService.notifyCustomer(order,
                    NotificationType.ORDER_UPDATE, "Waiting for a rider",
                    "Order " + number + " is packed and waiting for a rider.");

            case RIDER_ASSIGNED -> {
                notificationService.notifyCustomer(order, NotificationType.DELIVERY,
                        "A rider is on the way to the restaurant",
                        order.getRiderName() + " will bring you order " + number + ".");
                notificationService.notifyRider(order, NotificationType.DELIVERY,
                        "New delivery assigned",
                        "Collect order " + number + " from " + order.getRestaurantName() + ".");
                notificationService.notifyRestaurant(order, NotificationType.DELIVERY,
                        "Rider assigned",
                        order.getRiderName() + " is coming to collect order " + number + ".");
            }

            case PICKED_UP -> notificationService.notifyCustomer(order,
                    NotificationType.DELIVERY, "Your order has been collected",
                    order.getRiderName() + " has picked up order " + number + ".");

            case ON_THE_WAY -> notificationService.notifyCustomer(order,
                    NotificationType.DELIVERY, "Your order is on the way",
                    order.getRiderName() + " is heading to " + order.getDeliveryAddressLabel()
                            + " with order " + number + ".");

            case DELIVERED -> {
                notificationService.notifyCustomer(order, NotificationType.DELIVERY,
                        "Order delivered",
                        "Order " + number + " has been delivered. Enjoy your meal, and do "
                                + "leave a review.");
                notificationService.notifyRestaurant(order, NotificationType.ORDER_UPDATE,
                        "Order completed", "Order " + number + " was delivered successfully.");
            }

            case CANCELLED -> {
                notificationService.notifyCustomer(order, NotificationType.ORDER_UPDATE,
                        "Order cancelled", "Order " + number + " has been cancelled.");
                notificationService.notifyRestaurant(order, NotificationType.ORDER_UPDATE,
                        "Order cancelled",
                        "Order " + number + " was cancelled. " + order.getCancellationReason());
            }

            case PLACED -> notificationService.notifyRestaurant(order,
                    NotificationType.ORDER_UPDATE, "New order received",
                    "Order " + number + " is waiting for you to accept it.");
        }
    }
}
