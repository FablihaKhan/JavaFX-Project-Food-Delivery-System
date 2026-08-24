package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import com.foodexpress.ServiceFixture;
import com.foodexpress.dto.PlaceOrderRequest;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderStatusHistory;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.PaymentStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("OrderService - the order status machine")
class OrderServiceTest {

    private ServiceFixture app;
    private Customer customer;
    private Restaurant biryaniHouse;
    private User manager;
    private User admin;

    @BeforeEach
    void setUp() {
        app = new ServiceFixture();
        customer = app.customer();
        biryaniHouse = app.biryaniHouse();
        manager = app.managerOf(biryaniHouse);
        admin = app.admin();
    }

    /** Places a fresh PLACED order so each test starts from a known point. */
    private Order freshOrder() {
        app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
        return app.checkout.placeOrder(customer, PlaceOrderRequest.of(customer.getId(),
                customer.getDefaultAddress().orElseThrow().getId(),
                PaymentMethod.CASH_ON_DELIVERY, null));
    }

    @Nested
    @DisplayName("the transition table")
    class TransitionTable {

        @Test
        @DisplayName("only the documented transitions are legal")
        void documentedTransitionsOnly() {
            assertEquals(EnumSet.of(OrderStatus.ACCEPTED, OrderStatus.REJECTED,
                    OrderStatus.CANCELLED), OrderStatus.PLACED.allowedNext());
            assertEquals(EnumSet.of(OrderStatus.PREPARING, OrderStatus.CANCELLED),
                    OrderStatus.ACCEPTED.allowedNext());
            assertEquals(Set.of(OrderStatus.READY_FOR_PICKUP),
                    OrderStatus.PREPARING.allowedNext());
            assertEquals(Set.of(OrderStatus.RIDER_ASSIGNED),
                    OrderStatus.READY_FOR_PICKUP.allowedNext());
            assertEquals(Set.of(OrderStatus.PICKED_UP),
                    OrderStatus.RIDER_ASSIGNED.allowedNext());
            assertEquals(Set.of(OrderStatus.ON_THE_WAY), OrderStatus.PICKED_UP.allowedNext());
            assertEquals(Set.of(OrderStatus.DELIVERED), OrderStatus.ON_THE_WAY.allowedNext());
        }

        @Test
        @DisplayName("delivered, rejected and cancelled are terminal")
        void terminalStatuses() {
            assertTrue(OrderStatus.DELIVERED.isTerminal());
            assertTrue(OrderStatus.REJECTED.isTerminal());
            assertTrue(OrderStatus.CANCELLED.isTerminal());
            assertTrue(OrderStatus.DELIVERED.allowedNext().isEmpty());
        }

        @Test
        @DisplayName("the transition table cannot be modified from outside")
        void tableIsReadOnly() {
            assertThrows(UnsupportedOperationException.class,
                    () -> OrderStatus.PLACED.allowedNext().add(OrderStatus.DELIVERED));
        }
    }

    @Nested
    @DisplayName("valid status changes")
    class ValidChanges {

        @Test
        @DisplayName("an order runs the whole way from placed to delivered")
        void fullLifecycle() {
            Order order = freshOrder();

            app.orders.accept(order.getId(), manager);
            assertEquals(OrderStatus.ACCEPTED, order.getStatus());

            app.orders.startPreparing(order.getId(), manager);
            assertEquals(OrderStatus.PREPARING, order.getStatus());

            app.orders.markReadyForPickup(order.getId(), manager);
            assertEquals(OrderStatus.READY_FOR_PICKUP, order.getStatus());

            order.assignRider(app.rider().getId(), app.rider().getFullName());
            app.orders.changeStatus(order.getId(), OrderStatus.RIDER_ASSIGNED, admin, null);
            app.orders.changeStatus(order.getId(), OrderStatus.PICKED_UP, app.rider(), null);
            app.orders.changeStatus(order.getId(), OrderStatus.ON_THE_WAY, app.rider(), null);
            app.orders.changeStatus(order.getId(), OrderStatus.DELIVERED, app.rider(), null);

            assertEquals(OrderStatus.DELIVERED, order.getStatus());
        }

        @Test
        @DisplayName("every change appends exactly one history entry")
        void historyGrowsByOnePerChange() {
            Order order = freshOrder();
            int before = order.getStatusHistory().size();

            app.orders.accept(order.getId(), manager);
            assertEquals(before + 1, order.getStatusHistory().size());

            app.orders.startPreparing(order.getId(), manager);
            assertEquals(before + 2, order.getStatusHistory().size());
        }

        @Test
        @DisplayName("the history records who made the change and when")
        void historyRecordsTheActor() {
            Order order = freshOrder();
            app.orders.accept(order.getId(), manager);

            OrderStatusHistory latest =
                    order.getStatusHistory().get(order.getStatusHistory().size() - 1);
            assertEquals(OrderStatus.ACCEPTED, latest.getStatus());
            assertEquals(manager.getId(), latest.getChangedByUserId());
            assertTrue(latest.hasNote());
        }

        @Test
        @DisplayName("timestamps are stamped as the order progresses")
        void timestampsAreStamped() {
            Order order = freshOrder();

            app.orders.accept(order.getId(), manager);
            assertTrue(order.getAcceptedAt() != null);

            app.orders.startPreparing(order.getId(), manager);
            app.orders.markReadyForPickup(order.getId(), manager);
            assertTrue(order.getReadyAt() != null);
        }

        @Test
        @DisplayName("the history is read-only from outside the service")
        void historyIsReadOnly() {
            Order order = freshOrder();
            assertThrows(UnsupportedOperationException.class,
                    () -> order.getStatusHistory().clear());
        }
    }

    @Nested
    @DisplayName("status jumping is impossible")
    class InvalidChanges {

        @Test
        @DisplayName("a placed order cannot jump straight to delivered")
        void placedCannotJumpToDelivered() {
            Order order = freshOrder();

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.orders.changeStatus(order.getId(), OrderStatus.DELIVERED,
                            admin, null));

            assertTrue(e.getMessage().contains("cannot be moved"), e.getMessage());
            assertEquals(OrderStatus.PLACED, order.getStatus(),
                    "a refused transition must leave the status untouched");
        }

        @Test
        @DisplayName("a placed order cannot skip to preparing or ready")
        void placedCannotSkipAcceptance() {
            Order order = freshOrder();

            assertThrows(BusinessRuleException.class, () -> app.orders.changeStatus(
                    order.getId(), OrderStatus.PREPARING, admin, null));
            assertThrows(BusinessRuleException.class, () -> app.orders.changeStatus(
                    order.getId(), OrderStatus.READY_FOR_PICKUP, admin, null));
            assertThrows(BusinessRuleException.class, () -> app.orders.changeStatus(
                    order.getId(), OrderStatus.PICKED_UP, admin, null));
        }

        @Test
        @DisplayName("a refused transition adds no history entry")
        void refusedTransitionAddsNoHistory() {
            Order order = freshOrder();
            int before = order.getStatusHistory().size();

            assertThrows(BusinessRuleException.class, () -> app.orders.changeStatus(
                    order.getId(), OrderStatus.DELIVERED, admin, null));

            assertEquals(before, order.getStatusHistory().size());
        }

        @Test
        @DisplayName("a delivered order cannot move again")
        void deliveredIsFinal() {
            Order order = app.data.orders.findByStatus(OrderStatus.DELIVERED).get(0);

            assertThrows(BusinessRuleException.class, () -> app.orders.changeStatus(
                    order.getId(), OrderStatus.CANCELLED, admin, null));
            assertThrows(BusinessRuleException.class, () -> app.orders.changeStatus(
                    order.getId(), OrderStatus.ON_THE_WAY, admin, null));
        }

        @Test
        @DisplayName("an order cannot be moved to the status it is already in")
        void noSelfTransition() {
            Order order = freshOrder();

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.orders.changeStatus(order.getId(), OrderStatus.PLACED,
                            admin, null));
            assertTrue(e.getMessage().contains("already"), e.getMessage());
        }

        @Test
        @DisplayName("an unknown order id is reported clearly")
        void unknownOrder() {
            assertThrows(NotFoundException.class, () -> app.orders.changeStatus(
                    999_999L, OrderStatus.ACCEPTED, admin, null));
        }
    }

    @Nested
    @DisplayName("who may change what")
    class Entitlement {

        @Test
        @DisplayName("a manager cannot touch another restaurant's order")
        void managerCannotTouchAnotherRestaurantsOrder() {
            Order order = freshOrder();
            User otherManager = app.managerOf(app.burgerStation());

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.orders.accept(order.getId(), otherManager));

            assertTrue(e.getMessage().contains("another restaurant"), e.getMessage());
            assertEquals(OrderStatus.PLACED, order.getStatus());
        }

        @Test
        @DisplayName("a manager cannot perform a rider's transitions")
        void managerCannotDeliver() {
            Order order = freshOrder();
            app.orders.accept(order.getId(), manager);
            app.orders.startPreparing(order.getId(), manager);
            app.orders.markReadyForPickup(order.getId(), manager);

            order.assignRider(app.rider().getId(), app.rider().getFullName());
            app.orders.changeStatus(order.getId(), OrderStatus.RIDER_ASSIGNED, admin, null);

            assertThrows(BusinessRuleException.class, () -> app.orders.changeStatus(
                    order.getId(), OrderStatus.PICKED_UP, manager, null));
        }

        @Test
        @DisplayName("a rider cannot act on another rider's delivery")
        void riderCannotTakeAnotherRidersOrder() {
            Order order = freshOrder();
            app.orders.accept(order.getId(), manager);
            app.orders.startPreparing(order.getId(), manager);
            app.orders.markReadyForPickup(order.getId(), manager);

            order.assignRider(app.rider().getId(), app.rider().getFullName());
            app.orders.changeStatus(order.getId(), OrderStatus.RIDER_ASSIGNED, admin, null);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.orders.changeStatus(order.getId(), OrderStatus.PICKED_UP,
                            app.secondRider(), null));

            assertTrue(e.getMessage().contains("another rider"), e.getMessage());
        }

        @Test
        @DisplayName("a customer cannot act on someone else's order")
        void customerCannotTouchAnotherCustomersOrder() {
            Order order = freshOrder();
            Customer other = app.customer("rafid@foodexpress.com");

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.orders.cancel(order.getId(), other, "Not mine"));
            assertTrue(e.getMessage().contains("not your order"), e.getMessage());
        }

        @Test
        @DisplayName("a customer can only cancel, never accept or deliver")
        void customerCanOnlyCancel() {
            Order order = freshOrder();

            assertThrows(BusinessRuleException.class, () -> app.orders.changeStatus(
                    order.getId(), OrderStatus.ACCEPTED, customer, null));
        }

        @Test
        @DisplayName("an admin may make any legal transition")
        void adminIsUnrestricted() {
            Order order = freshOrder();

            app.orders.changeStatus(order.getId(), OrderStatus.ACCEPTED, admin, null);
            app.orders.changeStatus(order.getId(), OrderStatus.PREPARING, admin, null);

            assertEquals(OrderStatus.PREPARING, order.getStatus());
        }
    }

    @Nested
    @DisplayName("cancellation and rejection")
    class Endings {

        @Test
        @DisplayName("a customer can cancel while placed or accepted")
        void cancellableWindow() {
            Order placed = freshOrder();
            app.orders.cancel(placed.getId(), customer, "Changed my mind");
            assertEquals(OrderStatus.CANCELLED, placed.getStatus());

            Order accepted = freshOrder();
            app.orders.accept(accepted.getId(), manager);
            app.orders.cancel(accepted.getId(), customer, "Ordered by mistake");
            assertEquals(OrderStatus.CANCELLED, accepted.getStatus());
        }

        @Test
        @DisplayName("cancellation is refused once the kitchen has started")
        void cannotCancelOncePreparing() {
            Order order = freshOrder();
            app.orders.accept(order.getId(), manager);
            app.orders.startPreparing(order.getId(), manager);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.orders.cancel(order.getId(), customer, "Too late"));

            assertTrue(e.getMessage().contains("no longer be cancelled"), e.getMessage());
            assertEquals(OrderStatus.PREPARING, order.getStatus());
        }

        @Test
        @DisplayName("the cancellation reason is recorded and shown in the history")
        void reasonIsRecorded() {
            Order order = freshOrder();
            app.orders.cancel(order.getId(), customer, "Found something else");

            assertEquals("Found something else", order.getCancellationReason());
            assertTrue(order.getStatusHistory()
                    .get(order.getStatusHistory().size() - 1).getNote()
                    .contains("Found something else"));
        }

        @Test
        @DisplayName("a restaurant can reject a new order with a reason")
        void rejection() {
            Order order = freshOrder();
            app.orders.reject(order.getId(), manager, "Kitchen closing early");

            assertEquals(OrderStatus.REJECTED, order.getStatus());
            assertEquals("Kitchen closing early", order.getCancellationReason());
        }

        @Test
        @DisplayName("a cancelled order leaves the active list on both sides")
        void cancelledOrderLeavesActiveLists() {
            Order order = freshOrder();
            assertTrue(app.orders.activeOrdersOf(customer.getId()).contains(order));

            app.orders.cancel(order.getId(), customer, "Changed my mind");

            assertFalse(app.orders.activeOrdersOf(customer.getId()).contains(order));
            assertFalse(app.orders.incomingOrders(biryaniHouse.getId()).contains(order));
        }
    }

    @Nested
    @DisplayName("effects of a status change")
    class Effects {

        @Test
        @DisplayName("cash on delivery becomes PAID exactly when the order is delivered")
        void cashSettlesOnDelivery() {
            Order order = freshOrder();
            assertEquals(PaymentStatus.PENDING, order.getPayment().getStatus());

            app.orders.accept(order.getId(), manager);
            app.orders.startPreparing(order.getId(), manager);
            app.orders.markReadyForPickup(order.getId(), manager);
            assertEquals(PaymentStatus.PENDING, order.getPayment().getStatus(),
                    "cash must not settle before the food arrives");

            order.assignRider(app.rider().getId(), app.rider().getFullName());
            app.orders.changeStatus(order.getId(), OrderStatus.RIDER_ASSIGNED, admin, null);
            app.orders.changeStatus(order.getId(), OrderStatus.PICKED_UP, app.rider(), null);
            app.orders.changeStatus(order.getId(), OrderStatus.ON_THE_WAY, app.rider(), null);
            app.orders.changeStatus(order.getId(), OrderStatus.DELIVERED, app.rider(), null);

            assertEquals(PaymentStatus.PAID, order.getPayment().getStatus());
        }

        @Test
        @DisplayName("a prepaid order stays PAID rather than settling twice")
        void prepaidOrderIsUnaffected() {
            app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
            Order order = app.checkout.placeOrder(customer, PlaceOrderRequest.of(
                    customer.getId(), customer.getDefaultAddress().orElseThrow().getId(),
                    PaymentMethod.CARD_SIMULATION, null));
            assertEquals(PaymentStatus.PAID, order.getPayment().getStatus());

            app.orders.accept(order.getId(), manager);
            assertEquals(PaymentStatus.PAID, order.getPayment().getStatus());
        }

        @Test
        @DisplayName("accepting notifies the customer")
        void acceptanceNotifiesTheCustomer() {
            Order order = freshOrder();
            long before = app.notifications.unreadCount(customer.getId());

            app.orders.accept(order.getId(), manager);

            assertTrue(app.notifications.unreadCount(customer.getId()) > before);
        }

        @Test
        @DisplayName("cancelling notifies both the customer and the restaurant")
        void cancellationNotifiesBoth() {
            Order order = freshOrder();
            long customerBefore = app.notifications.unreadCount(customer.getId());
            long managerBefore = app.notifications.unreadCount(manager.getId());

            app.orders.cancel(order.getId(), customer, "Changed my mind");

            assertTrue(app.notifications.unreadCount(customer.getId()) > customerBefore);
            assertTrue(app.notifications.unreadCount(manager.getId()) > managerBefore);
        }
    }
}
