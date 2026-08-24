package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import com.foodexpress.ServiceFixture;
import com.foodexpress.dto.PlaceOrderRequest;
import com.foodexpress.dto.RiderEarnings;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.PaymentStatus;
import com.foodexpress.model.enums.RiderApprovalStatus;
import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("RiderService - deliveries and earnings")
class RiderServiceTest {

    private ServiceFixture app;
    private Rider rider;
    private Rider otherRider;
    private User adminUser;

    @BeforeEach
    void setUp() {
        app = new ServiceFixture();
        rider = app.rider();
        otherRider = app.secondRider();
        adminUser = app.admin();
    }

    /** A fresh order driven to READY_FOR_PICKUP. */
    private Order readyOrder() {
        Customer customer = app.customer();
        Restaurant restaurant = app.biryaniHouse();
        User manager = app.managerOf(restaurant);

        app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
        Order order = app.checkout.placeOrder(customer, PlaceOrderRequest.of(customer.getId(),
                customer.getDefaultAddress().orElseThrow().getId(),
                PaymentMethod.CASH_ON_DELIVERY, null));

        app.orders.accept(order.getId(), manager);
        app.orders.startPreparing(order.getId(), manager);
        app.orders.markReadyForPickup(order.getId(), manager);
        return order;
    }

    /** A fresh order already assigned to and accepted by the main rider. */
    private Order acceptedByRider() {
        Order order = readyOrder();
        DeliveryAssignment assignment =
                app.riderService.assignRider(order.getId(), rider.getId(), adminUser);
        app.riderService.acceptAssignment(assignment.getId(), rider);
        return order;
    }

    @Nested
    @DisplayName("going online and offline")
    class Availability {

        @Test
        @DisplayName("an approved rider can go online and offline")
        void toggleOnline() {
            assertTrue(app.riderService.setOnline(rider.getId(), true));
            assertFalse(app.riderService.setOnline(rider.getId(), false));
            assertTrue(app.riderService.toggleOnline(rider.getId()));
        }

        @Test
        @DisplayName("only an online, approved rider is assignable")
        void availabilityRules() {
            app.riderService.setOnline(rider.getId(), true);
            assertTrue(app.riderService.availableRiders().contains(rider));

            app.riderService.setOnline(rider.getId(), false);
            assertFalse(app.riderService.availableRiders().contains(rider));
        }

        @Test
        @DisplayName("a rider awaiting approval cannot go online")
        void pendingRiderCannotGoOnline() {
            Rider pending = app.data.riders.findAll().stream()
                    .filter(r -> r.getApprovalStatus() == RiderApprovalStatus.PENDING)
                    .findFirst().orElseThrow();

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.riderService.setOnline(pending.getId(), true));
            assertTrue(e.getMessage().contains("pending"), e.getMessage());
        }

        @Test
        @DisplayName("a blocked rider cannot go online")
        void blockedRiderCannotGoOnline() {
            app.riderService.setOnline(rider.getId(), false);
            rider.setStatus(com.foodexpress.model.enums.UserStatus.BLOCKED);

            assertThrows(BusinessRuleException.class,
                    () -> app.riderService.setOnline(rider.getId(), true));
        }

        @Test
        @DisplayName("going offline is always allowed, even when suspended")
        void goingOfflineIsAlwaysAllowed() {
            rider.setApprovalStatus(RiderApprovalStatus.SUSPENDED);
            assertFalse(app.riderService.setOnline(rider.getId(), false));
        }
    }

    @Nested
    @DisplayName("the delivery lifecycle")
    class Lifecycle {

        @Test
        @DisplayName("a rider accepts, collects, travels and delivers")
        void fullDelivery() {
            Order order = readyOrder();
            DeliveryAssignment assignment =
                    app.riderService.assignRider(order.getId(), rider.getId(), adminUser);
            assertEquals(OrderStatus.RIDER_ASSIGNED, order.getStatus());
            assertFalse(assignment.isAccepted());

            app.riderService.acceptAssignment(assignment.getId(), rider);
            assertTrue(assignment.isAccepted());

            app.riderService.markPickedUp(order.getId(), rider);
            assertEquals(OrderStatus.PICKED_UP, order.getStatus());

            app.riderService.markOnTheWay(order.getId(), rider);
            assertEquals(OrderStatus.ON_THE_WAY, order.getStatus());

            app.riderService.markDelivered(order.getId(), rider);
            assertEquals(OrderStatus.DELIVERED, order.getStatus());
        }

        @Test
        @DisplayName("a delivery cannot be collected before it is accepted")
        void mustAcceptFirst() {
            Order order = readyOrder();
            app.riderService.assignRider(order.getId(), rider.getId(), adminUser);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.riderService.markPickedUp(order.getId(), rider));
            assertTrue(e.getMessage().contains("Accept the delivery"), e.getMessage());
        }

        @Test
        @DisplayName("accepting twice is refused")
        void cannotAcceptTwice() {
            Order order = readyOrder();
            DeliveryAssignment assignment =
                    app.riderService.assignRider(order.getId(), rider.getId(), adminUser);
            app.riderService.acceptAssignment(assignment.getId(), rider);

            assertThrows(BusinessRuleException.class,
                    () -> app.riderService.acceptAssignment(assignment.getId(), rider));
        }

        @Test
        @DisplayName("the rider stages cannot be skipped")
        void stagesCannotBeSkipped() {
            Order order = acceptedByRider();

            assertThrows(BusinessRuleException.class,
                    () -> app.riderService.markOnTheWay(order.getId(), rider));
            assertThrows(BusinessRuleException.class,
                    () -> app.riderService.markDelivered(order.getId(), rider));
            assertEquals(OrderStatus.RIDER_ASSIGNED, order.getStatus());
        }

        @Test
        @DisplayName("every rider step appends a history entry")
        void historyGrows() {
            Order order = acceptedByRider();
            int before = order.getStatusHistory().size();

            app.riderService.markPickedUp(order.getId(), rider);
            app.riderService.markOnTheWay(order.getId(), rider);
            app.riderService.markDelivered(order.getId(), rider);

            assertEquals(before + 3, order.getStatusHistory().size());
        }
    }

    @Nested
    @DisplayName("one rider cannot touch another rider's delivery")
    class Isolation {

        @Test
        @DisplayName("another rider cannot accept the assignment")
        void cannotAcceptAnothersAssignment() {
            Order order = readyOrder();
            DeliveryAssignment assignment =
                    app.riderService.assignRider(order.getId(), rider.getId(), adminUser);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.riderService.acceptAssignment(assignment.getId(), otherRider));
            assertTrue(e.getMessage().contains("another rider"), e.getMessage());
        }

        @Test
        @DisplayName("another rider cannot collect, travel or deliver")
        void cannotDriveAnothersOrder() {
            Order order = acceptedByRider();

            assertThrows(BusinessRuleException.class,
                    () -> app.riderService.markPickedUp(order.getId(), otherRider));

            app.riderService.markPickedUp(order.getId(), rider);
            assertThrows(BusinessRuleException.class,
                    () -> app.riderService.markOnTheWay(order.getId(), otherRider));

            app.riderService.markOnTheWay(order.getId(), rider);
            assertThrows(BusinessRuleException.class,
                    () -> app.riderService.markDelivered(order.getId(), otherRider));
        }

        @Test
        @DisplayName("an order with no rider cannot be driven at all")
        void unassignedOrderCannotBeDriven() {
            Order order = readyOrder();

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.riderService.markPickedUp(order.getId(), rider));
            assertTrue(e.getMessage().contains("No rider"), e.getMessage());
        }

        @Test
        @DisplayName("a rider's history and active job are scoped to them")
        void historyIsScoped() {
            Order order = acceptedByRider();
            app.riderService.markPickedUp(order.getId(), rider);
            app.riderService.markOnTheWay(order.getId(), rider);
            app.riderService.markDelivered(order.getId(), rider);

            assertTrue(app.riderService.completedAssignmentsOf(rider.getId()).stream()
                    .anyMatch(a -> a.getOrderId() == order.getId()));
            assertFalse(app.riderService.completedAssignmentsOf(otherRider.getId()).stream()
                    .anyMatch(a -> a.getOrderId() == order.getId()));
        }
    }

    @Nested
    @DisplayName("completing a delivery")
    class Completion {

        @Test
        @DisplayName("cash on delivery becomes PAID exactly at delivery")
        void cashSettlesOnDelivery() {
            Order order = acceptedByRider();
            assertEquals(PaymentStatus.PENDING, order.getPayment().getStatus());

            app.riderService.markPickedUp(order.getId(), rider);
            app.riderService.markOnTheWay(order.getId(), rider);
            assertEquals(PaymentStatus.PENDING, order.getPayment().getStatus());

            app.riderService.markDelivered(order.getId(), rider);
            assertEquals(PaymentStatus.PAID, order.getPayment().getStatus());
        }

        @Test
        @DisplayName("the rider's earnings and delivery count grow")
        void earningsGrow() {
            BigDecimal earningsBefore = rider.getTotalEarnings();
            int deliveriesBefore = rider.getCompletedDeliveries();

            Order order = acceptedByRider();
            DeliveryAssignment assignment = app.data.riders
                    .findAssignmentByOrderId(order.getId()).orElseThrow();

            app.riderService.markPickedUp(order.getId(), rider);
            app.riderService.markOnTheWay(order.getId(), rider);
            app.riderService.markDelivered(order.getId(), rider);

            assertEquals(MoneyUtil.add(earningsBefore, assignment.getEarning()),
                    rider.getTotalEarnings());
            assertEquals(deliveriesBefore + 1, rider.getCompletedDeliveries());
        }

        @Test
        @DisplayName("the delivered timestamp is recorded on the assignment")
        void deliveredTimeIsRecorded() {
            Order order = acceptedByRider();
            DeliveryAssignment assignment = app.data.riders
                    .findAssignmentByOrderId(order.getId()).orElseThrow();

            app.riderService.markPickedUp(order.getId(), rider);
            app.riderService.markOnTheWay(order.getId(), rider);
            app.riderService.markDelivered(order.getId(), rider);

            assertTrue(assignment.isCompleted());
            assertTrue(assignment.getDeliveredAt() != null);
            assertTrue(assignment.getPickedUpAt() != null);
        }

        @Test
        @DisplayName("the customer and the restaurant are told")
        void bothPartiesAreNotified() {
            Order order = acceptedByRider();
            long customerBefore = app.notifications.unreadCount(order.getCustomerId());
            long managerBefore = app.notifications
                    .unreadCount(app.biryaniHouse().getManagerId());

            app.riderService.markPickedUp(order.getId(), rider);
            app.riderService.markOnTheWay(order.getId(), rider);
            app.riderService.markDelivered(order.getId(), rider);

            assertTrue(app.notifications.unreadCount(order.getCustomerId()) > customerBefore);
            assertTrue(app.notifications.unreadCount(app.biryaniHouse().getManagerId())
                    > managerBefore);
        }

        @Test
        @DisplayName("a delivered order leaves the rider's active list")
        void deliveredOrderLeavesActiveList() {
            Order order = acceptedByRider();
            assertTrue(app.riderService.activeOrdersOf(rider.getId()).contains(order));

            app.riderService.markPickedUp(order.getId(), rider);
            app.riderService.markOnTheWay(order.getId(), rider);
            app.riderService.markDelivered(order.getId(), rider);

            assertFalse(app.riderService.activeOrdersOf(rider.getId()).contains(order));

            // The demo rider also carries a seeded in-progress delivery, so the check is that
            // this particular assignment is finished, not that the rider has nothing at all.
            assertTrue(app.riderService.activeAssignmentOf(rider.getId())
                            .filter(assignment -> assignment.getOrderId() == order.getId())
                            .isEmpty(),
                    "the delivered order must no longer be the rider's active assignment");
        }
    }

    @Nested
    @DisplayName("earnings")
    class Earnings {

        @Test
        @DisplayName("an earning is the delivery fee plus a flat bonus")
        void earningFormula() {
            Order order = readyOrder();
            DeliveryAssignment assignment =
                    app.riderService.assignRider(order.getId(), rider.getId(), adminUser);

            assertEquals(MoneyUtil.add(order.getDeliveryFee(), MoneyUtil.of(20)),
                    assignment.getEarning());
        }

        @Test
        @DisplayName("a free-delivery order still pays the rider a minimum")
        void freeDeliveryStillPays() {
            Customer customer = app.customer();
            Restaurant restaurant = app.biryaniHouse();
            User manager = app.managerOf(restaurant);

            app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
            app.carts.applyCoupon(customer.getId(), "FREEDEL");
            Order order = app.checkout.placeOrder(customer, PlaceOrderRequest.of(
                    customer.getId(), customer.getDefaultAddress().orElseThrow().getId(),
                    PaymentMethod.CASH_ON_DELIVERY, null));

            assertEquals(MoneyUtil.ZERO, order.getDeliveryFee());

            app.orders.accept(order.getId(), manager);
            app.orders.startPreparing(order.getId(), manager);
            app.orders.markReadyForPickup(order.getId(), manager);

            DeliveryAssignment assignment =
                    app.riderService.assignRider(order.getId(), rider.getId(), adminUser);

            assertEquals(MoneyUtil.of(60), assignment.getEarning(),
                    "a rider must still be paid when the customer pays no delivery fee");
        }

        @Test
        @DisplayName("the earnings summary reflects completed deliveries")
        void earningsSummary() {
            RiderEarnings before = app.riderService.earningsOf(rider.getId());

            Order order = acceptedByRider();
            app.riderService.markPickedUp(order.getId(), rider);
            app.riderService.markOnTheWay(order.getId(), rider);
            app.riderService.markDelivered(order.getId(), rider);

            RiderEarnings after = app.riderService.earningsOf(rider.getId());

            assertEquals(before.deliveriesThisSession() + 1, after.deliveriesThisSession());
            assertTrue(after.earnedThisSession().compareTo(before.earnedThisSession()) > 0);
            assertTrue(after.lifetimeEarnings().compareTo(before.lifetimeEarnings()) > 0);
            assertEquals(2, after.lifetimeEarnings().scale());
        }
    }
}
