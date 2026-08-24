package com.foodexpress.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodexpress.TestFixture;

import java.util.List;

import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.Role;
import com.foodexpress.util.IdGenerator.Sequence;
import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("In-memory repositories")
class InMemoryRepositoryTest {

    private TestFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = TestFixture.loaded();
    }

    @Nested
    @DisplayName("safety of returned collections")
    class Encapsulation {

        @Test
        @DisplayName("findAll returns an unmodifiable snapshot, not the live storage")
        void findAllIsUnmodifiable() {
            List<User> all = fixture.users.findAll();
            assertThrows(UnsupportedOperationException.class, () -> all.remove(0));
        }

        @Test
        @DisplayName("mutating a returned snapshot cannot change the repository")
        void snapshotIsDetached() {
            long before = fixture.restaurants.count();
            List<Restaurant> snapshot = fixture.restaurants.findAll();
            assertThrows(UnsupportedOperationException.class, snapshot::clear);
            assertEquals(before, fixture.restaurants.count());
        }

        @Test
        @DisplayName("the observable views cannot be written through")
        void observableViewsAreReadOnly() {
            assertThrows(UnsupportedOperationException.class,
                    () -> fixture.users.observableUsers().clear());
            assertThrows(UnsupportedOperationException.class,
                    () -> fixture.orders.observableOrders().clear());
            assertThrows(UnsupportedOperationException.class,
                    () -> fixture.restaurants.observableRestaurants().clear());
            assertThrows(UnsupportedOperationException.class,
                    () -> fixture.coupons.observableCoupons().clear());
        }

        @Test
        @DisplayName("two calls to findAll return separate list instances")
        void snapshotsAreFresh() {
            assertNotSame(fixture.users.findAll(), fixture.users.findAll());
        }
    }

    @Nested
    @DisplayName("identity map and observable list stay in step")
    class Consistency {

        @Test
        @DisplayName("saving a new entity adds it to both the map and the observable list")
        void saveAddsToBoth() {
            long before = fixture.users.count();
            int listBefore = fixture.users.observableUsers().size();

            User user = new User(fixture.ids.next(Sequence.USER), "Test Person",
                    "test.person@foodexpress.com", "hash", "01711111111", Role.CUSTOMER);
            fixture.users.save(user);

            assertEquals(before + 1, fixture.users.count());
            assertEquals(listBefore + 1, fixture.users.observableUsers().size());
            assertTrue(fixture.users.observableUsers().contains(user));
        }

        @Test
        @DisplayName("saving an existing id replaces rather than duplicates")
        void saveReplaces() {
            User existing = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
            long before = fixture.users.count();
            int listBefore = fixture.users.observableUsers().size();

            existing.setFullName("Renamed Customer");
            fixture.users.save(existing);

            assertEquals(before, fixture.users.count());
            assertEquals(listBefore, fixture.users.observableUsers().size());
            assertEquals("Renamed Customer",
                    fixture.users.findById(existing.getId()).orElseThrow().getFullName());
        }

        @Test
        @DisplayName("deleting removes the entity from both the map and the observable list")
        void deleteRemovesFromBoth() {
            User user = new User(fixture.ids.next(Sequence.USER), "Temporary",
                    "temp@foodexpress.com", "hash", "01711111112", Role.CUSTOMER);
            fixture.users.save(user);

            assertTrue(fixture.users.deleteById(user.getId()));
            assertTrue(fixture.users.findById(user.getId()).isEmpty());
            assertFalse(fixture.users.observableUsers().contains(user));
        }

        @Test
        @DisplayName("deleting an unknown id reports that nothing was removed")
        void deleteUnknownId() {
            assertFalse(fixture.users.deleteById(999_999L));
        }
    }

    @Nested
    @DisplayName("user queries")
    class UserQueries {

        @Test
        @DisplayName("email lookup ignores case and surrounding spaces")
        void emailLookupIsForgiving() {
            assertTrue(fixture.users.findByEmail("  CUSTOMER@FoodExpress.COM ").isPresent());
            assertTrue(fixture.users.existsByEmail("Admin@foodexpress.com"));
            assertTrue(fixture.users.findByEmail("nobody@foodexpress.com").isEmpty());
            assertTrue(fixture.users.findByEmail(null).isEmpty());
        }

        @Test
        @DisplayName("role filtering returns only that role")
        void roleFiltering() {
            fixture.users.findByRole(Role.RIDER)
                    .forEach(user -> assertEquals(Role.RIDER, user.getRole()));
        }
    }

    @Nested
    @DisplayName("restaurant queries")
    class RestaurantQueries {

        @Test
        @DisplayName("search matches name, cuisine and area, ignoring case")
        void search() {
            assertFalse(fixture.restaurants.search("biryani").isEmpty());
            assertFalse(fixture.restaurants.search("BURGER").isEmpty());
            assertFalse(fixture.restaurants.search("gulshan").isEmpty());
            assertTrue(fixture.restaurants.search("sushi teriyaki xyz").isEmpty());
        }

        @Test
        @DisplayName("a blank search returns everything")
        void blankSearchReturnsAll() {
            assertEquals(fixture.restaurants.count(), fixture.restaurants.search("  ").size());
            assertEquals(fixture.restaurants.count(), fixture.restaurants.search(null).size());
        }

        @Test
        @DisplayName("findApproved excludes restaurants still awaiting approval")
        void approvedOnly() {
            assertTrue(fixture.restaurants.findApproved().size() < fixture.restaurants.count(),
                    "the fixture should contain at least one unapproved restaurant");
            fixture.restaurants.findApproved()
                    .forEach(restaurant -> assertTrue(restaurant.isApproved()));
        }

        @Test
        @DisplayName("category filtering ignores case")
        void categoryFiltering() {
            assertFalse(fixture.restaurants.findByCategory("biryani").isEmpty());
        }
    }

    @Nested
    @DisplayName("menu queries")
    class MenuQueries {

        @Test
        @DisplayName("available items exclude anything switched off")
        void availabilityFiltering() {
            Restaurant restaurant = fixture.restaurants.findApproved().get(0);
            MenuItem item = fixture.menus.findByRestaurantId(restaurant.getId()).get(0);

            item.setAvailable(false);
            fixture.menus.save(item);

            assertFalse(fixture.menus.findAvailableByRestaurantId(restaurant.getId())
                    .contains(item));
            assertTrue(fixture.menus.findByRestaurantId(restaurant.getId()).contains(item));
        }

        @Test
        @DisplayName("categories come back ordered by their display order")
        void categoriesAreOrdered() {
            Restaurant restaurant = fixture.restaurants.findApproved().get(0);
            List<MenuCategory> categories =
                    fixture.menus.findCategoriesByRestaurantId(restaurant.getId());

            for (int i = 1; i < categories.size(); i++) {
                assertTrue(categories.get(i - 1).getDisplayOrder()
                                <= categories.get(i).getDisplayOrder(),
                        "categories should be sorted by display order");
            }
        }

        @Test
        @DisplayName("deleting a category also removes the items inside it")
        void deletingACategoryRemovesItsItems() {
            Restaurant restaurant = fixture.restaurants.findApproved().get(0);
            MenuCategory category =
                    fixture.menus.findCategoriesByRestaurantId(restaurant.getId()).get(0);
            int itemsInCategory = fixture.menus.findByCategoryId(category.getId()).size();
            long itemsBefore = fixture.menus.count();

            assertTrue(itemsInCategory > 0, "the test needs a category that holds items");
            assertTrue(fixture.menus.deleteCategory(category.getId()));

            assertTrue(fixture.menus.findCategoryById(category.getId()).isEmpty());
            assertTrue(fixture.menus.findByCategoryId(category.getId()).isEmpty());
            assertEquals(itemsBefore - itemsInCategory, fixture.menus.count());
        }

        @Test
        @DisplayName("deleting an unknown category reports that nothing was removed")
        void deletingAnUnknownCategory() {
            assertFalse(fixture.menus.deleteCategory(999_999L));
        }
    }

    @Nested
    @DisplayName("order queries")
    class OrderQueries {

        @Test
        @DisplayName("orders come back newest first")
        void newestFirst() {
            List<Order> all = fixture.orders.findAll();
            for (int i = 1; i < all.size(); i++) {
                assertFalse(all.get(i - 1).getPlacedAt().isBefore(all.get(i).getPlacedAt()),
                        "orders should be sorted newest first");
            }
        }

        @Test
        @DisplayName("a customer only ever sees their own orders")
        void customerScoping() {
            User customer = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
            fixture.orders.findByCustomerId(customer.getId())
                    .forEach(order -> assertEquals(customer.getId(), order.getCustomerId()));
        }

        @Test
        @DisplayName("a restaurant only ever sees its own orders")
        void restaurantScoping() {
            Restaurant restaurant = fixture.restaurants.findApproved().get(0);
            fixture.orders.findByRestaurantId(restaurant.getId())
                    .forEach(order -> assertEquals(restaurant.getId(), order.getRestaurantId()));
        }

        @Test
        @DisplayName("active orders exclude delivered, cancelled and rejected ones")
        void activeOrdersExcludeTerminalStatuses() {
            User customer = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
            fixture.orders.findActiveByCustomerId(customer.getId())
                    .forEach(order -> assertTrue(order.getStatus().isActive()));
        }

        @Test
        @DisplayName("order numbers are unique and can be looked up case-insensitively")
        void orderNumberLookup() {
            Order order = fixture.orders.findAll().get(0);
            assertEquals(order.getId(), fixture.orders
                    .findByOrderNumber(order.getOrderNumber().toLowerCase())
                    .orElseThrow().getId());

            long distinct = fixture.orders.findAll().stream()
                    .map(Order::getOrderNumber).distinct().count();
            assertEquals(fixture.orders.count(), distinct, "order numbers must be unique");
        }

        @Test
        @DisplayName("status filtering returns only that status")
        void statusFiltering() {
            fixture.orders.findByStatus(OrderStatus.DELIVERED)
                    .forEach(order -> assertEquals(OrderStatus.DELIVERED, order.getStatus()));
        }
    }

    @Nested
    @DisplayName("coupon, review, rider and notification queries")
    class OtherQueries {

        @Test
        @DisplayName("coupon lookup ignores case and rejects blanks")
        void couponLookup() {
            assertTrue(fixture.coupons.findByCode("welcome20").isPresent());
            assertTrue(fixture.coupons.findByCode("  ").isEmpty());
            assertTrue(fixture.coupons.findByCode(null).isEmpty());
        }

        @Test
        @DisplayName("findActive excludes a coupon that has been switched off")
        void activeCoupons() {
            assertTrue(fixture.coupons.findActive().size() < fixture.coupons.count(),
                    "the fixture should contain at least one inactive coupon");
            fixture.coupons.findActive().forEach(coupon -> assertTrue(coupon.isUsable()));
        }

        @Test
        @DisplayName("restaurant and rider reviews are kept apart")
        void reviewTargets() {
            Restaurant restaurant = fixture.restaurants.findApproved().get(0);
            fixture.reviews.findByRestaurantId(restaurant.getId()).forEach(review ->
                    assertEquals(restaurant.getId(), review.getTargetId()));
        }

        @Test
        @DisplayName("assignments can be found by rider and by order")
        void assignmentLookup() {
            var assignment = fixture.riders.observableAssignments().get(0);
            assertTrue(fixture.riders.findAssignmentByOrderId(assignment.getOrderId()).isPresent());
            assertTrue(fixture.riders.findAssignmentsByRiderId(assignment.getRiderId())
                    .contains(assignment));
        }

        @Test
        @DisplayName("marking notifications read updates the unread count")
        void notificationReadState() {
            User customer = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
            long unreadBefore = fixture.notifications.countUnreadByUserId(customer.getId());
            assertTrue(unreadBefore > 0, "the demo customer should have unread notifications");

            var first = fixture.notifications.findUnreadByUserId(customer.getId()).get(0);
            assertTrue(fixture.notifications.markRead(first.getId()));
            assertFalse(fixture.notifications.markRead(first.getId()),
                    "marking an already-read notification changes nothing");
            assertEquals(unreadBefore - 1,
                    fixture.notifications.countUnreadByUserId(customer.getId()));

            fixture.notifications.markAllRead(customer.getId());
            assertEquals(0, fixture.notifications.countUnreadByUserId(customer.getId()));
        }

        @Test
        @DisplayName("only online, approved riders are assignable")
        void assignableRiders() {
            fixture.riders.findAvailableForAssignment().forEach(rider -> {
                assertTrue(rider.isOnline());
                assertTrue(rider.getApprovalStatus().canDeliver());
                assertFalse(rider.isBlocked());
            });
        }

        @Test
        @DisplayName("rider earnings are held as scaled BigDecimal")
        void riderEarningsAreMoney() {
            fixture.riders.findAll().forEach(rider ->
                    assertEquals(2, rider.getTotalEarnings().scale()));
            assertEquals(MoneyUtil.of(60),
                    MoneyUtil.add(MoneyUtil.of(40), MoneyUtil.of(20)));
        }
    }
}
