package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.foodexpress.ServiceFixture;
import com.foodexpress.dto.PlaceOrderRequest;
import com.foodexpress.exception.AuthException;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.model.Complaint;
import com.foodexpress.model.Customer;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.ComplaintStatus;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.RestaurantApprovalStatus;
import com.foodexpress.model.enums.RiderApprovalStatus;
import com.foodexpress.model.enums.Role;
import com.foodexpress.model.enums.UserStatus;
import com.foodexpress.service.RestaurantService.BrowseFilter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("AdminService - platform administration")
class AdminServiceTest {

    private ServiceFixture app;
    private AdminService admin;
    private User adminUser;

    @BeforeEach
    void setUp() {
        app = new ServiceFixture();
        admin = app.adminService;
        adminUser = app.admin();
    }

    /** Drives a fresh order all the way to READY_FOR_PICKUP so it can be assigned. */
    private Order orderReadyForPickup() {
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

    @Nested
    @DisplayName("blocking accounts")
    class Blocking {

        @Test
        @DisplayName("a blocked user can no longer sign in")
        void blockedUserCannotSignIn() {
            Customer customer = app.customer();
            assertDoesNotThrow(() -> app.auth.login("customer@foodexpress.com", "customer123"));
            app.auth.logout();

            admin.setBlocked(customer.getId(), true);

            assertThrows(AuthException.class,
                    () -> app.auth.login("customer@foodexpress.com", "customer123"));
        }

        @Test
        @DisplayName("unblocking restores access")
        void unblockingRestoresAccess() {
            Customer customer = app.customer();
            admin.setBlocked(customer.getId(), true);
            admin.setBlocked(customer.getId(), false);

            assertEquals(UserStatus.ACTIVE, customer.getStatus());
            assertDoesNotThrow(() -> app.auth.login("customer@foodexpress.com", "customer123"));
        }

        @Test
        @DisplayName("toggling flips the state both ways")
        void toggling() {
            Customer customer = app.customer();
            assertEquals(UserStatus.BLOCKED, admin.toggleBlocked(customer.getId()));
            assertEquals(UserStatus.ACTIVE, admin.toggleBlocked(customer.getId()));
        }

        @Test
        @DisplayName("blocking a rider takes them offline immediately")
        void blockingARiderTakesThemOffline() {
            Rider rider = app.rider();
            assertTrue(rider.isOnline());

            admin.setBlocked(rider.getId(), true);

            assertFalse(rider.isOnline());
            assertFalse(app.data.riders.findAvailableForAssignment().contains(rider));
        }

        @Test
        @DisplayName("the only active administrator cannot be blocked")
        void cannotBlockTheLastAdmin() {
            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> admin.setBlocked(adminUser.getId(), true));

            assertTrue(e.getMessage().contains("only active administrator"), e.getMessage());
            assertFalse(adminUser.isBlocked());
        }

        @Test
        @DisplayName("the blocked user is told what happened")
        void blockedUserIsNotified() {
            Customer customer = app.customer();
            long before = app.notifications.unreadCount(customer.getId());

            admin.setBlocked(customer.getId(), true);

            assertTrue(app.notifications.unreadCount(customer.getId()) > before);
        }
    }

    @Nested
    @DisplayName("restaurant approval")
    class RestaurantApproval {

        @Test
        @DisplayName("approving makes a pending restaurant visible to customers")
        void approvalMakesItVisible() {
            Restaurant pending = admin.restaurantsAwaitingApproval().get(0);
            Customer customer = app.customer();

            assertFalse(app.restaurants.browse(BrowseFilter.defaults(), customer)
                    .contains(pending));

            admin.setRestaurantApproval(pending.getId(), RestaurantApprovalStatus.APPROVED);

            assertTrue(app.restaurants.browse(BrowseFilter.defaults(), customer)
                    .contains(pending));
        }

        @Test
        @DisplayName("rejecting hides a restaurant and closes it")
        void rejectionHidesAndCloses() {
            Restaurant restaurant = app.biryaniHouse();
            assertTrue(restaurant.isOpen());

            admin.setRestaurantApproval(restaurant.getId(), RestaurantApprovalStatus.REJECTED);

            assertFalse(restaurant.isOpen(),
                    "a rejected restaurant must not still look open to customers");
            assertFalse(app.restaurants.browse(BrowseFilter.defaults(), app.customer())
                    .contains(restaurant));
        }

        @Test
        @DisplayName("a rejected restaurant cannot receive orders")
        void rejectedRestaurantCannotReceiveOrders() {
            Restaurant restaurant = app.biryaniHouse();
            admin.setRestaurantApproval(restaurant.getId(), RestaurantApprovalStatus.REJECTED);

            assertThrows(BusinessRuleException.class,
                    () -> app.carts.addItem(app.customer().getId(), app.kacchi().getId(), 1));
        }

        @Test
        @DisplayName("the manager is told about the decision")
        void managerIsNotified() {
            Restaurant pending = admin.restaurantsAwaitingApproval().get(0);
            long before = app.notifications.unreadCount(pending.getManagerId());

            admin.setRestaurantApproval(pending.getId(), RestaurantApprovalStatus.APPROVED);

            assertTrue(app.notifications.unreadCount(pending.getManagerId()) > before);
        }
    }

    @Nested
    @DisplayName("rider approval")
    class RiderApproval {

        @Test
        @DisplayName("a pending rider cannot go online until approved")
        void pendingRiderCannotGoOnline() {
            Rider pending = admin.ridersAwaitingApproval().get(0);

            assertThrows(BusinessRuleException.class,
                    () -> app.riderService.setOnline(pending.getId(), true));

            admin.setRiderApproval(pending.getId(), RiderApprovalStatus.APPROVED);
            assertTrue(app.riderService.setOnline(pending.getId(), true));
        }

        @Test
        @DisplayName("suspending takes a rider offline immediately")
        void suspensionTakesThemOffline() {
            Rider rider = app.rider();
            assertTrue(rider.isOnline());

            admin.setRiderApproval(rider.getId(), RiderApprovalStatus.SUSPENDED);

            assertFalse(rider.isOnline());
            assertFalse(admin.assignableRiders().contains(rider));
        }

        @Test
        @DisplayName("a suspended rider cannot be assigned a delivery")
        void suspendedRiderCannotBeAssigned() {
            Order order = orderReadyForPickup();
            Rider rider = app.rider();
            admin.setRiderApproval(rider.getId(), RiderApprovalStatus.SUSPENDED);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> admin.assignRider(order.getId(), rider.getId(), adminUser));
            assertTrue(e.getMessage().contains("not available"), e.getMessage());
        }
    }

    @Nested
    @DisplayName("rider assignment")
    class Assignment {

        @Test
        @DisplayName("assigning creates the link, sets the rider and moves the status")
        void assignmentDoesEverything() {
            Order order = orderReadyForPickup();
            Rider rider = app.rider();

            DeliveryAssignment assignment =
                    admin.assignRider(order.getId(), rider.getId(), adminUser);

            assertEquals(order.getId(), assignment.getOrderId());
            assertEquals(rider.getId(), assignment.getRiderId());
            assertTrue(order.hasRider());
            assertEquals(rider.getId(), order.getRiderId());
            assertEquals(rider.getFullName(), order.getRiderName());
            assertEquals(OrderStatus.RIDER_ASSIGNED, order.getStatus());
        }

        @Test
        @DisplayName("the assignment appends a history entry")
        void historyIsAppended() {
            Order order = orderReadyForPickup();
            int before = order.getStatusHistory().size();

            admin.assignRider(order.getId(), app.rider().getId(), adminUser);

            assertEquals(before + 1, order.getStatusHistory().size());
            assertEquals(OrderStatus.RIDER_ASSIGNED,
                    order.getStatusHistory().get(order.getStatusHistory().size() - 1)
                            .getStatus());
        }

        @Test
        @DisplayName("the rider and the customer are both notified")
        void bothPartiesAreNotified() {
            Order order = orderReadyForPickup();
            Rider rider = app.rider();
            long riderBefore = app.notifications.unreadCount(rider.getId());
            long customerBefore = app.notifications.unreadCount(order.getCustomerId());

            admin.assignRider(order.getId(), rider.getId(), adminUser);

            assertTrue(app.notifications.unreadCount(rider.getId()) > riderBefore);
            assertTrue(app.notifications.unreadCount(order.getCustomerId()) > customerBefore);
        }

        @Test
        @DisplayName("an order that is not ready cannot be assigned")
        void orderMustBeReady() {
            Customer customer = app.customer();
            app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
            Order placed = app.checkout.placeOrder(customer, PlaceOrderRequest.of(
                    customer.getId(), customer.getDefaultAddress().orElseThrow().getId(),
                    PaymentMethod.CASH_ON_DELIVERY, null));

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> admin.assignRider(placed.getId(), app.rider().getId(), adminUser));

            assertTrue(e.getMessage().contains("ready for pickup"), e.getMessage());
            assertEquals(OrderStatus.PLACED, placed.getStatus());
        }

        @Test
        @DisplayName("an offline rider cannot be assigned")
        void riderMustBeOnline() {
            Order order = orderReadyForPickup();
            Rider offline = app.secondRider();
            assertFalse(offline.isOnline());

            assertThrows(BusinessRuleException.class,
                    () -> admin.assignRider(order.getId(), offline.getId(), adminUser));
        }

        @Test
        @DisplayName("an order cannot be assigned to two riders")
        void noDoubleAssignment() {
            Order order = orderReadyForPickup();
            admin.assignRider(order.getId(), app.rider().getId(), adminUser);

            app.riderService.setOnline(app.secondRider().getId(), true);

            assertThrows(BusinessRuleException.class,
                    () -> admin.assignRider(order.getId(), app.secondRider().getId(), adminUser));
        }

        @Test
        @DisplayName("an assigned order leaves the waiting list")
        void assignedOrderLeavesTheQueue() {
            Order order = orderReadyForPickup();
            assertTrue(admin.ordersAwaitingRider().contains(order));

            admin.assignRider(order.getId(), app.rider().getId(), adminUser);

            assertFalse(admin.ordersAwaitingRider().contains(order));
        }
    }

    @Nested
    @DisplayName("complaints")
    class Complaints {

        @Test
        @DisplayName("resolving a complaint closes it and tells the customer")
        void resolving() {
            Complaint complaint = admin.openComplaints().get(0);
            long before = app.notifications.unreadCount(complaint.getRaisedByUserId());

            admin.updateComplaint(complaint.getId(), ComplaintStatus.RESOLVED,
                    "Refunded as demo credit.");

            assertEquals(ComplaintStatus.RESOLVED, complaint.getStatus());
            assertFalse(complaint.isOpen());
            assertEquals("Refunded as demo credit.", complaint.getResolutionNote());
            assertTrue(app.notifications.unreadCount(complaint.getRaisedByUserId()) > before);
        }

        @Test
        @DisplayName("moving a complaint into review keeps it open")
        void inReviewStaysOpen() {
            Complaint complaint = admin.openComplaints().stream()
                    .filter(c -> c.getStatus() == ComplaintStatus.OPEN)
                    .findFirst().orElseThrow();

            admin.updateComplaint(complaint.getId(), ComplaintStatus.IN_REVIEW, "");

            assertTrue(complaint.isOpen());
            assertTrue(admin.openComplaints().contains(complaint));
        }

        @Test
        @DisplayName("complaints come back newest first")
        void newestFirst() {
            List<Complaint> all = admin.allComplaints();
            for (int i = 1; i < all.size(); i++) {
                assertFalse(all.get(i - 1).getCreatedAt().isBefore(all.get(i).getCreatedAt()));
            }
        }
    }

    @Nested
    @DisplayName("demo data reset")
    class Reset {

        @Test
        @DisplayName("a reset restores the original dataset and discards new orders")
        void resetDiscardsSessionWork() {
            Customer customer = app.customer();
            long ordersBefore = app.data.orders.count();

            app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
            app.checkout.placeOrder(customer, PlaceOrderRequest.of(customer.getId(),
                    customer.getDefaultAddress().orElseThrow().getId(),
                    PaymentMethod.CASH_ON_DELIVERY, null));
            assertEquals(ordersBefore + 1, app.data.orders.count());

            admin.resetDemoData();

            assertEquals(ordersBefore, app.data.orders.count());
        }

        @Test
        @DisplayName("a reset discards live carts, which point at the old dataset")
        void resetDiscardsCarts() {
            Customer customer = app.customer();
            app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
            assertFalse(app.carts.cartOf(customer.getId()).isEmpty());

            admin.resetDemoData();

            assertTrue(app.carts.cartOf(customer.getId()).isEmpty(),
                    "a cart holding ids from the previous dataset must not survive a reset");
        }

        @Test
        @DisplayName("a reset undoes blocking and approval changes")
        void resetUndoesAdminChanges() {
            Customer customer = app.customer();
            admin.setBlocked(customer.getId(), true);
            Restaurant pending = admin.restaurantsAwaitingApproval().get(0);
            admin.setRestaurantApproval(pending.getId(), RestaurantApprovalStatus.APPROVED);

            admin.resetDemoData();

            assertFalse(app.data.users.findByEmail("customer@foodexpress.com")
                    .orElseThrow().isBlocked());
            assertEquals(1, admin.restaurantsAwaitingApproval().size());
        }

        @Test
        @DisplayName("the demo accounts still work after a reset")
        void demoAccountsSurvive() {
            admin.resetDemoData();

            assertDoesNotThrow(() -> app.auth.login("customer@foodexpress.com", "customer123"));
            app.auth.logout();
            assertDoesNotThrow(() -> app.auth.login("admin@foodexpress.com", "admin123"));
        }
    }

    @Nested
    @DisplayName("reading")
    class Reading {

        @Test
        @DisplayName("the admin sees every account, restaurant, rider and order")
        void adminSeesEverything() {
            assertEquals(app.data.users.count(), admin.allUsers().size());
            assertEquals(app.data.restaurants.count(), admin.allRestaurants().size());
            assertEquals(app.data.riders.count(), admin.allRiders().size());
            assertEquals(app.data.orders.count(), admin.allOrders().size());
        }

        @Test
        @DisplayName("role filtering works")
        void roleFiltering() {
            admin.usersOfRole(Role.RIDER)
                    .forEach(user -> assertEquals(Role.RIDER, user.getRole()));
        }
    }
}
