package com.foodexpress.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.foodexpress.dto.RiderEarnings;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Order;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.repository.OrderRepository;
import com.foodexpress.repository.RiderRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;
import com.foodexpress.util.MoneyUtil;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Riders, their assignments and their earnings.
 *
 * <p>Owns the {@link DeliveryAssignment} lifecycle: an admin creates one, the rider accepts it,
 * and the rider then drives the order through pickup and delivery. Every rider-facing operation
 * checks the assignment belongs to that rider, so one rider can never act on another's order.</p>
 */
public class RiderService {

    private static final Logger log = LoggerFactory.getLogger(RiderService.class);

    /** Flat bonus on top of the delivery fee, so a free-delivery order still pays the rider. */
    private static final BigDecimal DELIVERY_BONUS = MoneyUtil.of(20);
    private static final BigDecimal MINIMUM_EARNING = MoneyUtil.of(40);

    private final RiderRepository riders;
    private final OrderRepository orders;
    private final OrderService orderService;

    private final IdGenerator ids;

    public RiderService(RiderRepository riders, OrderRepository orders, OrderService orderService,
                        IdGenerator ids) {
        this.riders = riders;
        this.orders = orders;
        this.orderService = orderService;
        this.ids = ids;
    }

    // =========================================================================
    // Availability
    // =========================================================================

    public Rider require(long riderId) {
        return riders.findById(riderId).orElseThrow(
                () -> new NotFoundException("That rider could not be found."));
    }

    /**
     * Puts a rider online or offline.
     *
     * @return the rider's online state after the call
     * @throws BusinessRuleException when an unapproved or blocked rider tries to go online
     */
    public boolean setOnline(long riderId, boolean online) {
        Rider rider = require(riderId);

        if (online) {
            if (!rider.getApprovalStatus().canDeliver()) {
                throw new BusinessRuleException(
                        "Your rider account is " + rider.getApprovalStatus().getLabel().toLowerCase()
                                + ", so you cannot go online yet.");
            }
            if (rider.isBlocked()) {
                throw new BusinessRuleException(
                        "Your account has been blocked, so you cannot go online.");
            }
        }

        rider.setOnline(online);
        riders.save(rider);
        return rider.isOnline();
    }

    public boolean toggleOnline(long riderId) {
        return setOnline(riderId, !require(riderId).isOnline());
    }

    /** Riders an admin can hand a delivery to right now. */
    public List<Rider> availableRiders() {
        return riders.findAvailableForAssignment();
    }

    public List<Rider> allRiders() {
        return riders.findAll();
    }

    // =========================================================================
    // Assignment
    // =========================================================================

    /**
     * Gives a ready order to a rider.
     *
     * <p>Creates the {@link DeliveryAssignment}, records the rider on the order, and moves the
     * order to {@code RIDER_ASSIGNED} through {@link OrderService}, which appends the history
     * entry and sends the notifications.</p>
     *
     * @param actor the admin making the assignment
     */
    public DeliveryAssignment assignRider(long orderId, long riderId, User actor) {
        Order order = orderService.require(orderId);
        Rider rider = require(riderId);

        if (order.getStatus() != OrderStatus.READY_FOR_PICKUP) {
            throw new BusinessRuleException(
                    "Only an order that is ready for pickup can be given to a rider. Order "
                            + order.getOrderNumber() + " is "
                            + order.getStatus().getLabel().toLowerCase() + ".");
        }
        if (!rider.isAvailableForAssignment()) {
            throw new BusinessRuleException(rider.getFullName()
                    + " is not available: a rider must be approved and online to take a delivery.");
        }
        if (riders.findAssignmentByOrderId(orderId).isPresent()) {
            throw new BusinessRuleException(
                    "Order " + order.getOrderNumber() + " already has a rider assigned.");
        }

        DeliveryAssignment assignment = new DeliveryAssignment(ids.next(Sequence.ASSIGNMENT),
                order.getId(), order.getOrderNumber(), rider.getId(), order.getRestaurantName(),
                order.getDeliveryAddress(), earningFor(order));
        riders.saveAssignment(assignment);

        order.assignRider(rider.getId(), rider.getFullName());
        orderService.changeStatus(order.getId(), OrderStatus.RIDER_ASSIGNED, actor,
                "Rider " + rider.getFullName() + " assigned to the order.");

        log.info("Order {} assigned to rider {}", order.getOrderNumber(), rider.getFullName());
        return assignment;
    }

    /** What a rider earns for one delivery: the delivery fee plus a flat bonus. */
    private static BigDecimal earningFor(Order order) {
        BigDecimal base = MoneyUtil.isPositive(order.getDeliveryFee())
                ? order.getDeliveryFee()
                : MINIMUM_EARNING;
        return MoneyUtil.add(base, DELIVERY_BONUS);
    }

    // =========================================================================
    // The rider's own work
    // =========================================================================

    /** The rider's current job, if they have one. */
    public Optional<DeliveryAssignment> activeAssignmentOf(long riderId) {
        return riders.findAssignmentsByRiderId(riderId).stream()
                .filter(assignment -> !assignment.isCompleted())
                .findFirst();
    }

    /** The order behind an assignment. */
    public Order orderOf(DeliveryAssignment assignment) {
        return orderService.require(assignment.getOrderId());
    }

    public List<DeliveryAssignment> assignmentsOf(long riderId) {
        return riders.findAssignmentsByRiderId(riderId);
    }

    public List<DeliveryAssignment> completedAssignmentsOf(long riderId) {
        return riders.findCompletedAssignmentsByRiderId(riderId);
    }

    /** Orders currently carried by a rider, for their dashboard. */
    public List<Order> activeOrdersOf(long riderId) {
        return orders.findByRiderId(riderId).stream()
                .filter(order -> order.getStatus().isActive())
                .toList();
    }

    /**
     * The rider accepts the job they were given.
     *
     * @throws BusinessRuleException when the assignment belongs to another rider
     */
    public DeliveryAssignment acceptAssignment(long assignmentId, Rider rider) {
        DeliveryAssignment assignment = requireOwned(assignmentId, rider);

        if (assignment.isAccepted()) {
            throw new BusinessRuleException("You have already accepted this delivery.");
        }
        assignment.accept();
        riders.saveAssignment(assignment);
        return assignment;
    }

    /** Rider collects the food from the restaurant. */
    public Order markPickedUp(long orderId, Rider rider) {
        DeliveryAssignment assignment = requireAssignmentForOrder(orderId, rider);
        if (!assignment.isAccepted()) {
            throw new BusinessRuleException(
                    "Accept the delivery before marking it as picked up.");
        }

        Order order = orderService.changeStatus(orderId, OrderStatus.PICKED_UP, rider,
                "Rider collected the order from the restaurant.");
        assignment.setPickedUpAt(LocalDateTime.now());
        riders.saveAssignment(assignment);
        return order;
    }

    /** Rider is on the road. */
    public Order markOnTheWay(long orderId, Rider rider) {
        requireAssignmentForOrder(orderId, rider);
        return orderService.changeStatus(orderId, OrderStatus.ON_THE_WAY, rider,
                "Rider is on the way to the customer.");
    }

    /**
     * Rider completes the delivery.
     *
     * <p>This is where the money lands: the delivered timestamp is set, the rider's earnings
     * and delivery count grow, and a cash-on-delivery payment becomes {@code PAID}. The
     * payment change and the notifications are done by {@link OrderService}; the earnings are
     * this service's own responsibility.</p>
     */
    public Order markDelivered(long orderId, Rider rider) {
        DeliveryAssignment assignment = requireAssignmentForOrder(orderId, rider);

        Order order = orderService.changeStatus(orderId, OrderStatus.DELIVERED, rider,
                "Order delivered to the customer.");

        assignment.setDeliveredAt(LocalDateTime.now());
        riders.saveAssignment(assignment);

        rider.addEarnings(assignment.getEarning());
        rider.incrementCompletedDeliveries();
        riders.save(rider);

        log.info("Rider {} completed order {} and earned {}", rider.getFullName(),
                order.getOrderNumber(), MoneyUtil.format(assignment.getEarning()));
        return order;
    }

    // =========================================================================
    // Earnings
    // =========================================================================

    /** A rider's earnings, computed from their completed assignments. */
    public RiderEarnings earningsOf(long riderId) {
        Rider rider = require(riderId);
        List<DeliveryAssignment> completed = completedAssignmentsOf(riderId);

        BigDecimal thisSession = MoneyUtil.ZERO;
        long totalMinutes = 0;
        int timed = 0;

        for (DeliveryAssignment assignment : completed) {
            thisSession = MoneyUtil.add(thisSession, assignment.getEarning());
            long minutes = assignment.getDeliveryMinutes();
            if (minutes >= 0) {
                totalMinutes += minutes;
                timed++;
            }
        }

        BigDecimal average = completed.isEmpty() ? MoneyUtil.ZERO
                : MoneyUtil.normalize(thisSession.divide(BigDecimal.valueOf(completed.size()),
                MoneyUtil.SCALE + 2, MoneyUtil.ROUNDING));

        return new RiderEarnings(rider.getTotalEarnings(), thisSession, average,
                rider.getCompletedDeliveries(), completed.size(),
                (int) assignmentsOf(riderId).stream().filter(a -> !a.isCompleted()).count(),
                timed == 0 ? 0 : (int) (totalMinutes / timed),
                rider.getRating(), rider.getRatingCount());
    }

    // =========================================================================
    // Guards
    // =========================================================================

    /** Fails unless the assignment belongs to this rider. */
    private DeliveryAssignment requireOwned(long assignmentId, Rider rider) {
        DeliveryAssignment assignment = riders.findAssignmentById(assignmentId).orElseThrow(
                () -> new NotFoundException("That delivery could not be found."));

        if (!assignment.belongsTo(rider.getId())) {
            throw new BusinessRuleException("This delivery is assigned to another rider.");
        }
        return assignment;
    }

    /** Fails unless this rider is the one carrying that order. */
    private DeliveryAssignment requireAssignmentForOrder(long orderId, Rider rider) {
        DeliveryAssignment assignment = riders.findAssignmentByOrderId(orderId).orElseThrow(
                () -> new BusinessRuleException("No rider has been assigned to this order yet."));

        if (!assignment.belongsTo(rider.getId())) {
            throw new BusinessRuleException("This delivery is assigned to another rider.");
        }
        return assignment;
    }
}
