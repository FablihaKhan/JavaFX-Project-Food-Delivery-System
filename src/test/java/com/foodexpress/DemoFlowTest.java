package com.foodexpress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import com.foodexpress.dto.AdminDashboardStats;
import com.foodexpress.dto.CartTotals;
import com.foodexpress.dto.PlaceOrderRequest;
import com.foodexpress.dto.SalesSummary;
import com.foodexpress.model.Customer;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.PaymentStatus;
import com.foodexpress.model.enums.ReviewTarget;
import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The complete demonstration flow from the specification, start to finish.
 *
 * <p>One customer orders, a manager accepts and prepares, an admin assigns a rider, the rider
 * delivers, the customer reviews, the admin reads the updated analytics and finally resets the
 * demo data. Each step also checks that the change is visible from the <em>other</em> roles'
 * points of view, which is the whole point of the shared in-memory repositories.</p>
 */
@DisplayName("The complete demonstration flow")
class DemoFlowTest {

    @Test
    @DisplayName("customer orders, restaurant prepares, admin assigns, rider delivers, "
            + "customer reviews, admin resets")
    void endToEnd() {
        ServiceFixture app = new ServiceFixture();

        // ---------------------------------------------------------------- 1
        // The customer signs in.
        User signedIn = app.auth.login("customer@foodexpress.com", "customer123");
        assertEquals(com.foodexpress.model.enums.Role.CUSTOMER, signedIn.getRole());
        Customer customer = app.customer();

        // ---------------------------------------------------------------- 2
        // They pick a restaurant and add food to the cart.
        Restaurant restaurant = app.biryaniHouse();
        assertTrue(app.restaurants.browse(
                com.foodexpress.service.RestaurantService.BrowseFilter.defaults(), customer)
                .contains(restaurant), "the restaurant must be browsable");

        app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
        app.carts.addItem(customer.getId(), app.borhani().getId(), 2);
        assertEquals(4, app.carts.cartOf(customer.getId()).getTotalQuantity());

        // ---------------------------------------------------------------- 3
        // They apply a coupon and the total drops by exactly the capped amount.
        CartTotals beforeCoupon = app.carts.totalsFor(customer.getId());
        assertTrue(app.carts.applyCoupon(customer.getId(), "WELCOME20").accepted());

        CartTotals withCoupon = app.carts.totalsFor(customer.getId());
        assertEquals(MoneyUtil.of(150), withCoupon.discount(),
                "WELCOME20 is 20% capped at BDT 150");
        assertEquals(MoneyUtil.subtract(beforeCoupon.grandTotal(), MoneyUtil.of(150)),
                withCoupon.grandTotal());

        // ---------------------------------------------------------------- 4
        // They place the order.
        Order order = app.checkout.placeOrder(customer, PlaceOrderRequest.of(customer.getId(),
                customer.getDefaultAddress().orElseThrow().getId(),
                PaymentMethod.CASH_ON_DELIVERY, "Ring the bell twice."));

        assertEquals(OrderStatus.PLACED, order.getStatus());
        assertEquals(withCoupon.grandTotal(), order.getGrandTotal(),
                "the charged total must equal what the cart showed");
        assertTrue(app.carts.cartOf(customer.getId()).isEmpty(), "the cart must be cleared");
        assertEquals(PaymentStatus.PENDING, order.getPayment().getStatus());

        // ---------------------------------------------------------------- 5
        // The restaurant manager signs in and sees the order immediately, then accepts it.
        app.auth.logout();
        User manager = app.auth.login("manager@foodexpress.com", "manager123");

        assertTrue(app.orders.incomingOrders(restaurant.getId()).contains(order),
                "the manager must see the customer's order without a restart");

        app.orders.accept(order.getId(), manager);
        assertEquals(OrderStatus.ACCEPTED, order.getStatus());

        // ---------------------------------------------------------------- 6
        // The manager cooks it and marks it ready.
        app.orders.startPreparing(order.getId(), manager);
        assertEquals(OrderStatus.PREPARING, order.getStatus());

        app.orders.markReadyForPickup(order.getId(), manager);
        assertEquals(OrderStatus.READY_FOR_PICKUP, order.getStatus());

        // ---------------------------------------------------------------- 7
        // The admin signs in, sees it waiting, and assigns an online rider.
        app.auth.logout();
        User adminUser = app.auth.login("admin@foodexpress.com", "admin123");

        assertTrue(app.adminService.ordersAwaitingRider().contains(order));
        Rider rider = app.rider();
        assertTrue(app.adminService.assignableRiders().contains(rider));

        DeliveryAssignment assignment =
                app.adminService.assignRider(order.getId(), rider.getId(), adminUser);

        assertEquals(OrderStatus.RIDER_ASSIGNED, order.getStatus());
        assertEquals(rider.getId(), order.getRiderId());
        assertFalse(app.adminService.ordersAwaitingRider().contains(order));

        // ---------------------------------------------------------------- 8
        // The rider signs in, accepts, collects and sets off.
        app.auth.logout();
        app.auth.login("rider@foodexpress.com", "rider123");

        app.riderService.acceptAssignment(assignment.getId(), rider);
        app.riderService.markPickedUp(order.getId(), rider);
        assertEquals(OrderStatus.PICKED_UP, order.getStatus());

        app.riderService.markOnTheWay(order.getId(), rider);
        assertEquals(OrderStatus.ON_THE_WAY, order.getStatus());

        // ---------------------------------------------------------------- 9
        // The rider delivers: the payment settles and the earning is credited.
        BigDecimal earningsBefore = rider.getTotalEarnings();

        app.riderService.markDelivered(order.getId(), rider);

        assertEquals(OrderStatus.DELIVERED, order.getStatus());
        assertEquals(PaymentStatus.PAID, order.getPayment().getStatus(),
                "cash on delivery settles when the rider completes the delivery");
        assertNotNull(order.getDeliveredAt());
        assertEquals(MoneyUtil.add(earningsBefore, assignment.getEarning()),
                rider.getTotalEarnings());

        // --------------------------------------------------------------- 10
        // The customer signs back in, sees the full timeline, and reviews both parties.
        app.auth.logout();
        app.auth.login("customer@foodexpress.com", "customer123");

        assertEquals(8, order.getStatusHistory().size(),
                "the timeline should record all eight steps from placed to delivered");
        assertTrue(order.findHistoryFor(OrderStatus.PLACED).isPresent());
        assertTrue(order.findHistoryFor(OrderStatus.DELIVERED).isPresent());

        app.reviews.reviewRestaurant(order.getId(), customer.getId(), 5,
                "Everything arrived hot and on time.");
        app.reviews.reviewRider(order.getId(), customer.getId(), 5, "Very polite rider.");

        assertEquals(2, app.reviews.reviewsForOrder(order.getId()).size());
        assertFalse(app.reviews.canReview(order, customer.getId(), ReviewTarget.RESTAURANT),
                "an order can be reviewed only once per target");

        // --------------------------------------------------------------- 11
        // The admin sees the updated analytics, including this order.
        app.auth.logout();
        app.auth.login("admin@foodexpress.com", "admin123");

        AdminDashboardStats stats = app.analytics.platformStats();
        SalesSummary sales = app.analytics.salesFor(restaurant.getId());

        assertTrue(stats.deliveredOrders() >= 4,
                "the three seeded delivered orders plus this one");
        assertTrue(sales.completedOrders() >= 1);
        assertTrue(sales.grossRevenue().compareTo(order.getGrandTotal()) >= 0);
        assertTrue(sales.topItems().stream()
                        .anyMatch(item -> item.name().equals("Kacchi Biryani")),
                "the ordered dish should show up in the best sellers");
        assertTrue(sales.reviewCount() >= 1);

        // --------------------------------------------------------------- 12
        // The admin resets the demo data and everything returns to the starting state.
        long ordersBeforeReset = app.data.orders.count();
        app.adminService.resetDemoData();

        assertEquals(ordersBeforeReset - 1, app.data.orders.count(),
                "the order placed during the demo should be gone");
        assertTrue(app.data.orders.findByOrderNumber(order.getOrderNumber()).isEmpty());
        assertTrue(app.carts.cartOf(customer.getId()).isEmpty());

        // The demo accounts still work after the reset, so the demo can simply start again.
        app.auth.logout();
        assertEquals(com.foodexpress.model.enums.Role.CUSTOMER,
                app.auth.login("customer@foodexpress.com", "customer123").getRole());
    }

    @Test
    @DisplayName("a change in one role's screen is visible to the others without a restart")
    void crossRoleVisibility() {
        ServiceFixture app = new ServiceFixture();
        Restaurant restaurant = app.biryaniHouse();
        User manager = app.managerOf(restaurant);
        Customer customer = app.customer();

        // The manager closes the restaurant; the customer can no longer order from it.
        app.restaurants.setOpen((com.foodexpress.model.RestaurantManager) manager,
                restaurant.getId(), false);
        assertFalse(app.restaurants.browse(
                        com.foodexpress.service.RestaurantService.BrowseFilter.defaults()
                                .withOpenOnly(true), customer)
                .contains(restaurant));

        // Reopening puts it straight back.
        app.restaurants.setOpen((com.foodexpress.model.RestaurantManager) manager,
                restaurant.getId(), true);
        assertTrue(app.restaurants.browse(
                        com.foodexpress.service.RestaurantService.BrowseFilter.defaults()
                                .withOpenOnly(true), customer)
                .contains(restaurant));

        // The manager marks a dish sold out; the customer cannot add it.
        app.menus.toggleAvailability(restaurant.getId(), app.kacchi().getId());
        assertFalse(app.menus.customerMenu(restaurant.getId()).stream()
                .anyMatch(section -> section.items().contains(app.kacchi())));

        // The admin blocks the customer; the customer can no longer sign in.
        app.adminService.setBlocked(customer.getId(), true);
        assertTrue(app.data.users.findById(customer.getId()).orElseThrow().isBlocked());
    }
}
