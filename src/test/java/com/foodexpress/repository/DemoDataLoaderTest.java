package com.foodexpress.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodexpress.TestFixture;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import com.foodexpress.model.Coupon;
import com.foodexpress.model.Customer;
import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.CouponType;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentStatus;
import com.foodexpress.model.enums.RestaurantApprovalStatus;
import com.foodexpress.model.enums.Role;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.util.PasswordEncoder;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("DemoDataLoader - the seeded dataset")
class DemoDataLoaderTest {

    private TestFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = TestFixture.loaded();
    }

    @Nested
    @DisplayName("required counts")
    class Counts {

        @Test
        @DisplayName("at least 1 admin, 3 customers, 3 managers and 2 riders exist")
        void userCounts() {
            assertEquals(1, fixture.users.findByRole(Role.ADMIN).size());
            assertTrue(fixture.users.findByRole(Role.CUSTOMER).size() >= 3,
                    "expected at least 3 customers");
            assertTrue(fixture.users.findByRole(Role.RESTAURANT_MANAGER).size() >= 3,
                    "expected at least 3 restaurant managers");
            assertTrue(fixture.riders.count() >= 2, "expected at least 2 riders");
        }

        @Test
        @DisplayName("at least 3 restaurants across at least 4 cuisine categories")
        void restaurantCounts() {
            assertTrue(fixture.restaurants.count() >= 3, "expected at least 3 restaurants");
            assertTrue(fixture.restaurants.findAllCategories().size() >= 4,
                    "expected at least 4 restaurant categories, got "
                            + fixture.restaurants.findAllCategories());
        }

        @Test
        @DisplayName("every restaurant has 3 to 5 menu categories and at least 8 items")
        void menuCounts() {
            for (Restaurant restaurant : fixture.restaurants.findAll()) {
                List<MenuCategory> categories =
                        fixture.menus.findCategoriesByRestaurantId(restaurant.getId());
                List<MenuItem> items = fixture.menus.findByRestaurantId(restaurant.getId());

                assertTrue(categories.size() >= 3 && categories.size() <= 5,
                        restaurant.getName() + " should have 3-5 menu categories, has "
                                + categories.size());
                assertTrue(items.size() >= 8,
                        restaurant.getName() + " should have at least 8 menu items, has "
                                + items.size());
            }
        }

        @Test
        @DisplayName("at least 4 customer addresses exist across the demo customers")
        void addressCount() {
            long addresses = fixture.users.findByRole(Role.CUSTOMER).stream()
                    .map(Customer.class::cast)
                    .mapToLong(customer -> customer.getAddresses().size())
                    .sum();
            assertTrue(addresses >= 4, "expected at least 4 addresses, got " + addresses);
        }

        @Test
        @DisplayName("at least 3 coupons, 8 orders, reviews, notifications and complaints exist")
        void otherCounts() {
            assertTrue(fixture.coupons.count() >= 3, "expected at least 3 coupons");
            assertTrue(fixture.orders.count() >= 8, "expected at least 8 orders");
            assertTrue(fixture.reviews.count() > 0, "expected seeded reviews");
            assertTrue(fixture.notifications.count() > 0, "expected seeded notifications");
            assertTrue(fixture.store.complaints().size() >= 3, "expected at least 3 complaints");
        }

        @Test
        @DisplayName("at least 3 delivered and 2 active orders exist")
        void orderStatusCoverage() {
            assertTrue(fixture.orders.findByStatus(OrderStatus.DELIVERED).size() >= 3,
                    "expected at least 3 delivered orders");

            long active = fixture.orders.findAll().stream()
                    .filter(order -> order.getStatus().isActive())
                    .count();
            assertTrue(active >= 2, "expected at least 2 active orders, got " + active);
        }

        @Test
        @DisplayName("the seeded orders cover a broad spread of statuses")
        void statusSpread() {
            Set<OrderStatus> present = fixture.orders.findAll().stream()
                    .map(Order::getStatus)
                    .collect(java.util.stream.Collectors.toSet());

            assertTrue(present.containsAll(Set.of(
                            OrderStatus.PLACED, OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                            OrderStatus.READY_FOR_PICKUP, OrderStatus.RIDER_ASSIGNED,
                            OrderStatus.ON_THE_WAY, OrderStatus.DELIVERED,
                            OrderStatus.CANCELLED, OrderStatus.REJECTED)),
                    "seeded statuses were " + present);
        }
    }

    @Nested
    @DisplayName("demo accounts")
    class DemoAccounts {

        @Test
        @DisplayName("all four documented sign-ins exist with the right role")
        void accountsExistWithCorrectRoles() {
            assertRole("customer@foodexpress.com", Role.CUSTOMER);
            assertRole("manager@foodexpress.com", Role.RESTAURANT_MANAGER);
            assertRole("rider@foodexpress.com", Role.RIDER);
            assertRole("admin@foodexpress.com", Role.ADMIN);
        }

        @Test
        @DisplayName("the documented passwords verify against the stored BCrypt hashes")
        void passwordsMatchTheDocumentedValues() {
            assertPassword("customer@foodexpress.com", "customer123");
            assertPassword("manager@foodexpress.com", "manager123");
            assertPassword("rider@foodexpress.com", "rider123");
            assertPassword("admin@foodexpress.com", "admin123");
        }

        @Test
        @DisplayName("no plain password is stored on any account")
        void passwordsAreHashedNotStored() {
            for (User user : fixture.users.findAll()) {
                assertNotNull(user.getPasswordHash());
                assertTrue(user.getPasswordHash().startsWith("$2a$"),
                        user.getEmail() + " should hold a BCrypt hash");
                assertFalse(user.getPasswordHash().contains("123"),
                        user.getEmail() + " must not store the plain password");
            }
        }

        @Test
        @DisplayName("a wrong password does not verify")
        void wrongPasswordFails() {
            User customer = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
            assertFalse(PasswordEncoder.matches("wrong-password", customer.getPasswordHash()));
        }

        private void assertRole(String email, Role expected) {
            User user = fixture.users.findByEmail(email)
                    .orElseThrow(() -> new AssertionError("missing demo account " + email));
            assertEquals(expected, user.getRole());
        }

        private void assertPassword(String email, String plainPassword) {
            User user = fixture.users.findByEmail(email).orElseThrow();
            assertTrue(PasswordEncoder.matches(plainPassword, user.getPasswordHash()),
                    plainPassword + " should verify for " + email);
        }
    }

    @Nested
    @DisplayName("named demo content")
    class NamedContent {

        @Test
        @DisplayName("the three documented restaurants are present")
        void restaurantsByName() {
            List<String> names = fixture.restaurants.findAll().stream()
                    .map(Restaurant::getName).toList();
            assertTrue(names.contains("Dhaka Biryani House"), names.toString());
            assertTrue(names.contains("Burger Station"), names.toString());
            assertTrue(names.contains("Pizza Corner"), names.toString());
        }

        @Test
        @DisplayName("the documented sample menu items are present")
        void sampleMenuItems() {
            List<String> items = fixture.menus.findAll().stream().map(MenuItem::getName).toList();
            for (String expected : List.of("Kacchi Biryani", "Chicken Biryani", "Beef Tehari",
                    "Borhani", "Classic Beef Burger", "Crispy Chicken Burger", "French Fries",
                    "BBQ Chicken Pizza", "Margherita Pizza", "Soft Drinks")) {
                assertTrue(items.contains(expected), "missing sample menu item: " + expected);
            }
        }

        @Test
        @DisplayName("the three documented coupons carry the documented rules")
        void couponRules() {
            Coupon welcome = fixture.coupons.findByCode("WELCOME20").orElseThrow();
            assertEquals(CouponType.PERCENTAGE, welcome.getType());
            assertEquals(20, welcome.getPercentage());
            assertEquals(MoneyUtil.of(150), welcome.getMaxDiscount());

            Coupon save100 = fixture.coupons.findByCode("SAVE100").orElseThrow();
            assertEquals(CouponType.FIXED_AMOUNT, save100.getType());
            assertEquals(MoneyUtil.of(100), save100.getAmount());
            assertEquals(MoneyUtil.of(500), save100.getMinimumOrder());

            Coupon freeDelivery = fixture.coupons.findByCode("FREEDEL").orElseThrow();
            assertEquals(CouponType.FREE_DELIVERY, freeDelivery.getType());
        }

        @Test
        @DisplayName("a pending restaurant and a pending rider exist for the admin to act on")
        void pendingApprovals() {
            assertTrue(fixture.restaurants.findAll().stream()
                            .anyMatch(r -> r.getApprovalStatus() == RestaurantApprovalStatus.PENDING),
                    "expected a restaurant awaiting approval");
            assertTrue(fixture.riders.findAll().stream()
                            .anyMatch(r -> r.getApprovalStatus()
                                    == com.foodexpress.model.enums.RiderApprovalStatus.PENDING),
                    "expected a rider awaiting approval");
        }

        @Test
        @DisplayName("at least one rider is online and assignable")
        void anAssignableRiderExists() {
            assertFalse(fixture.riders.findAvailableForAssignment().isEmpty(),
                    "expected at least one online, approved rider");
        }
    }

    @Nested
    @DisplayName("data integrity")
    class Integrity {

        @Test
        @DisplayName("every manager owns exactly the restaurant that points back at them")
        void managerRestaurantLinkIsConsistent() {
            for (Restaurant restaurant : fixture.restaurants.findAll()) {
                assertNotNull(restaurant.getManagerId(),
                        restaurant.getName() + " should have a manager");
                Restaurant back = fixture.restaurants
                        .findByManagerId(restaurant.getManagerId()).orElseThrow();
                assertEquals(restaurant.getId(), back.getId());
            }
        }

        @Test
        @DisplayName("every menu item belongs to a category of its own restaurant")
        void menuItemsBelongToTheirRestaurantsCategories() {
            for (MenuItem item : fixture.menus.findAll()) {
                MenuCategory category = fixture.menus.findCategoryById(item.getCategoryId())
                        .orElseThrow(() -> new AssertionError(
                                item.getName() + " points at a missing category"));
                assertEquals(item.getRestaurantId(), category.getRestaurantId(),
                        item.getName() + " is in a category of another restaurant");
            }
        }

        @Test
        @DisplayName("every order total equals subtotal - discount + delivery + service")
        void orderTotalsAreArithmeticallyCorrect() {
            for (Order order : fixture.orders.findAll()) {
                BigDecimal expected = MoneyUtil.atLeastZero(MoneyUtil.add(
                        MoneyUtil.add(
                                MoneyUtil.subtract(order.getSubtotal(), order.getDiscount()),
                                order.getDeliveryFee()),
                        order.getServiceFee()));
                assertEquals(expected, order.getGrandTotal(),
                        order.getOrderNumber() + " total does not match its components");
            }
        }

        @Test
        @DisplayName("every order subtotal equals the sum of its line totals")
        void subtotalsMatchLineItems() {
            for (Order order : fixture.orders.findAll()) {
                BigDecimal sum = MoneyUtil.ZERO;
                for (OrderItem item : order.getItems()) {
                    sum = MoneyUtil.add(sum, item.getLineTotal());
                }
                assertEquals(sum, order.getSubtotal(),
                        order.getOrderNumber() + " subtotal does not match its items");
            }
        }

        @Test
        @DisplayName("every money field carries the two-decimal money scale")
        void moneyUsesTheStandardScale() {
            for (Order order : fixture.orders.findAll()) {
                assertEquals(2, order.getGrandTotal().scale(), order.getOrderNumber());
                assertEquals(2, order.getSubtotal().scale(), order.getOrderNumber());
                assertEquals(2, order.getDiscount().scale(), order.getOrderNumber());
            }
            for (MenuItem item : fixture.menus.findAll()) {
                assertEquals(2, item.getPrice().scale(), item.getName());
            }
        }

        @Test
        @DisplayName("every order has a payment and a non-empty status history")
        void ordersHavePaymentsAndHistory() {
            for (Order order : fixture.orders.findAll()) {
                assertNotNull(order.getPayment(),
                        order.getOrderNumber() + " should have a payment");
                assertFalse(order.getStatusHistory().isEmpty(),
                        order.getOrderNumber() + " should have status history");
                assertEquals(OrderStatus.PLACED, order.getStatusHistory().get(0).getStatus(),
                        order.getOrderNumber() + " should start at PLACED");
                assertEquals(order.getStatus(),
                        order.getStatusHistory().get(order.getStatusHistory().size() - 1)
                                .getStatus(),
                        order.getOrderNumber() + " history should end at its current status");
            }
        }

        @Test
        @DisplayName("order items are snapshots, not live references to the menu")
        void orderItemsAreSnapshots() {
            Order order = fixture.orders.findByStatus(OrderStatus.DELIVERED).get(0);
            OrderItem line = order.getItems().get(0);
            MenuItem menuItem = fixture.menus.findById(line.getMenuItemId()).orElseThrow();

            String originalName = line.getItemName();
            BigDecimal originalPrice = line.getUnitPrice();

            menuItem.setName("Renamed after the order");
            menuItem.setPrice(MoneyUtil.of(9999));
            fixture.menus.save(menuItem);

            assertEquals(originalName, line.getItemName(),
                    "renaming the menu item must not rewrite order history");
            assertEquals(originalPrice, line.getUnitPrice(),
                    "repricing the menu item must not rewrite order history");
        }

        @Test
        @DisplayName("cash on delivery is only PAID once the order is delivered")
        void cashPaymentsSettleOnDelivery() {
            for (Order order : fixture.orders.findAll()) {
                if (!order.getPayment().getMethod().isPaidOnDelivery()) {
                    continue;
                }
                if (order.getStatus() == OrderStatus.DELIVERED) {
                    assertEquals(PaymentStatus.PAID, order.getPayment().getStatus(),
                            order.getOrderNumber() + " was delivered so cash should be PAID");
                } else {
                    assertEquals(PaymentStatus.PENDING, order.getPayment().getStatus(),
                            order.getOrderNumber() + " is not delivered so cash stays PENDING");
                }
            }
        }

        @Test
        @DisplayName("every delivered order has a rider and a completed assignment")
        void deliveredOrdersHaveAssignments() {
            for (Order order : fixture.orders.findByStatus(OrderStatus.DELIVERED)) {
                assertTrue(order.hasRider(), order.getOrderNumber() + " should have a rider");
                var assignment = fixture.riders.findAssignmentByOrderId(order.getId())
                        .orElseThrow(() -> new AssertionError(
                                order.getOrderNumber() + " has no delivery assignment"));
                assertTrue(assignment.isCompleted(),
                        order.getOrderNumber() + " assignment should be completed");
            }
        }

        @Test
        @DisplayName("every review points at a delivered order placed by its author")
        void reviewsAreEligible() {
            fixture.reviews.findAll().forEach(review -> {
                Order order = fixture.orders.findById(review.getOrderId()).orElseThrow();
                assertEquals(OrderStatus.DELIVERED, order.getStatus(),
                        "only delivered orders may be reviewed");
                assertEquals(order.getCustomerId(), review.getCustomerId(),
                        "a review must come from the order's own customer");
            });
        }

        @Test
        @DisplayName("a rider profile and its user account are the same object")
        void riderIsAlsoAUser() {
            Rider rider = fixture.riders.findAll().get(0);
            User asUser = fixture.users.findById(rider.getId()).orElseThrow();
            assertSame(rider, asUser, "the rider and user records must not diverge");
        }
    }
}
