package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodexpress.ServiceFixture;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.RestaurantManager;
import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Restaurant ownership - a manager can only touch their own restaurant")
class RestaurantOwnershipTest {

    private ServiceFixture app;
    private Restaurant biryaniHouse;
    private Restaurant burgerStation;
    private RestaurantManager biryaniManager;
    private RestaurantManager burgerManager;

    @BeforeEach
    void setUp() {
        app = new ServiceFixture();
        biryaniHouse = app.biryaniHouse();
        burgerStation = app.burgerStation();
        biryaniManager = (RestaurantManager) app.managerOf(biryaniHouse);
        burgerManager = (RestaurantManager) app.managerOf(burgerStation);
    }

    @Nested
    @DisplayName("resolving a manager's restaurant")
    class Resolution {

        @Test
        @DisplayName("each manager resolves to exactly one restaurant, and it is theirs")
        void managerResolvesToOwnRestaurant() {
            assertEquals(biryaniHouse.getId(),
                    app.restaurants.requireForManager(biryaniManager.getId()).getId());
            assertEquals(burgerStation.getId(),
                    app.restaurants.requireForManager(burgerManager.getId()).getId());
            assertNotEquals(biryaniHouse.getId(), burgerStation.getId());
        }

        @Test
        @DisplayName("the ownership guard accepts the owner and refuses everyone else")
        void ownershipGuard() {
            assertEquals(biryaniHouse.getId(),
                    app.restaurants.requireOwnedBy(biryaniManager, biryaniHouse.getId()).getId());

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.restaurants.requireOwnedBy(biryaniManager, burgerStation.getId()));
            assertTrue(e.getMessage().contains("another account"), e.getMessage());
        }
    }

    @Nested
    @DisplayName("open and close")
    class OpenClose {

        @Test
        @DisplayName("a manager can open and close their own restaurant")
        void toggleOwnRestaurant() {
            assertFalse(app.restaurants.setOpen(biryaniManager, biryaniHouse.getId(), false));
            assertFalse(app.data.restaurants.findById(biryaniHouse.getId())
                    .orElseThrow().isOpen());

            assertTrue(app.restaurants.setOpen(biryaniManager, biryaniHouse.getId(), true));
            assertTrue(app.restaurants.toggleOpen(biryaniManager, biryaniHouse.getId()) == false);
        }

        @Test
        @DisplayName("a manager cannot close another restaurant")
        void cannotToggleAnotherRestaurant() {
            boolean before = burgerStation.isOpen();

            assertThrows(BusinessRuleException.class,
                    () -> app.restaurants.setOpen(biryaniManager, burgerStation.getId(), false));

            assertEquals(before, app.data.restaurants.findById(burgerStation.getId())
                    .orElseThrow().isOpen());
        }

        @Test
        @DisplayName("closing stops customers ordering immediately")
        void closingBlocksCustomers() {
            var customer = app.customer();
            app.restaurants.setOpen(biryaniManager, biryaniHouse.getId(), false);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.carts.addItem(customer.getId(), app.kacchi().getId(), 1));
            assertTrue(e.getMessage().contains("closed"), e.getMessage());
        }
    }

    @Nested
    @DisplayName("profile editing")
    class ProfileEditing {

        @Test
        @DisplayName("a manager can edit their own profile and customers see it at once")
        void editOwnProfile() {
            app.restaurants.updateProfile(biryaniManager, biryaniHouse.getId(),
                    "Old Dhaka Biryani House", "Now with a bigger kitchen.", "Biryani",
                    "Dhanmondi", "01911000011", MoneyUtil.of(75), MoneyUtil.of(300), 30, 20);

            Restaurant reloaded =
                    app.data.restaurants.findById(biryaniHouse.getId()).orElseThrow();
            assertEquals("Old Dhaka Biryani House", reloaded.getName());
            assertEquals(MoneyUtil.of(75), reloaded.getDeliveryFee());
            assertEquals(MoneyUtil.of(300), reloaded.getMinimumOrder());
            assertEquals(50, reloaded.getEstimatedMinutes());

            assertTrue(app.restaurants.browse(
                            RestaurantService.BrowseFilter.defaults()
                                    .withQuery("Old Dhaka"), app.customer())
                    .contains(reloaded));
        }

        @Test
        @DisplayName("a manager cannot edit another restaurant's profile")
        void cannotEditAnotherProfile() {
            String original = burgerStation.getName();

            assertThrows(BusinessRuleException.class,
                    () -> app.restaurants.updateProfile(biryaniManager, burgerStation.getId(),
                            "Hijacked", "", "Burgers", "Banani", "01911000012",
                            MoneyUtil.of(1), MoneyUtil.ZERO, 10, 10));

            assertEquals(original,
                    app.data.restaurants.findById(burgerStation.getId()).orElseThrow().getName());
        }

        @Test
        @DisplayName("invalid profile values are rejected")
        void validation() {
            assertThrows(ValidationException.class,
                    () -> app.restaurants.updateProfile(biryaniManager, biryaniHouse.getId(),
                            "ab", "", "Biryani", "Dhanmondi", "01911000011",
                            MoneyUtil.of(60), MoneyUtil.of(250), 25, 25));

            assertThrows(ValidationException.class,
                    () -> app.restaurants.updateProfile(biryaniManager, biryaniHouse.getId(),
                            "Valid Name", "", "Biryani", "Dhanmondi", "01911000011",
                            MoneyUtil.of(-1), MoneyUtil.of(250), 25, 25));

            assertThrows(BusinessRuleException.class,
                    () -> app.restaurants.updateProfile(biryaniManager, biryaniHouse.getId(),
                            "Valid Name", "", "Biryani", "Dhanmondi", "01911000011",
                            MoneyUtil.of(60), MoneyUtil.of(250), 0, 25));

            assertThrows(BusinessRuleException.class,
                    () -> app.restaurants.updateProfile(biryaniManager, biryaniHouse.getId(),
                            "Valid Name", "", "Biryani", "Dhanmondi", "01911000011",
                            MoneyUtil.of(60), MoneyUtil.of(250), 25, 999));
        }
    }

    @Nested
    @DisplayName("menu isolation")
    class MenuIsolation {

        @Test
        @DisplayName("a manager's menu contains only their own items")
        void menuIsScoped() {
            app.menus.managerMenu(biryaniHouse.getId()).forEach(section ->
                    section.items().forEach(item ->
                            assertEquals(biryaniHouse.getId(), item.getRestaurantId())));
        }

        @Test
        @DisplayName("a change to one menu leaves the other untouched")
        void menusAreIndependent() {
            int burgerItemsBefore = app.menus.itemsOf(burgerStation.getId()).size();

            var category = app.menus.categoriesOf(biryaniHouse.getId()).get(0);
            app.menus.addItem(biryaniHouse.getId(), category.getId(), "New Special", "",
                    MoneyUtil.of(300), "🍛", false, false, true);

            assertEquals(burgerItemsBefore, app.menus.itemsOf(burgerStation.getId()).size());
        }

        @Test
        @DisplayName("a new item is orderable by customers straight away")
        void newItemIsImmediatelyOrderable() {
            var customer = app.customer();
            var category = app.menus.categoriesOf(biryaniHouse.getId()).get(0);

            MenuItem added = app.menus.addItem(biryaniHouse.getId(), category.getId(),
                    "Special of the Day", "Today only.", MoneyUtil.of(350), "🍛",
                    false, false, true);

            app.carts.addItem(customer.getId(), added.getId(), 1);
            assertTrue(app.carts.cartOf(customer.getId()).findItem(added.getId()).isPresent());
        }

        @Test
        @DisplayName("marking an item sold out stops customers adding it at once")
        void soldOutItemCannotBeAdded() {
            var customer = app.customer();
            MenuItem kacchi = app.kacchi();

            app.menus.toggleAvailability(biryaniHouse.getId(), kacchi.getId());

            assertThrows(BusinessRuleException.class,
                    () -> app.carts.addItem(customer.getId(), kacchi.getId(), 1));
        }
    }

    @Nested
    @DisplayName("order isolation")
    class OrderIsolation {

        @Test
        @DisplayName("a restaurant's order list contains only its own orders")
        void ordersAreScoped() {
            app.orders.ordersOfRestaurant(biryaniHouse.getId()).forEach(order ->
                    assertEquals(biryaniHouse.getId(), order.getRestaurantId()));
            app.orders.incomingOrders(burgerStation.getId()).forEach(order ->
                    assertEquals(burgerStation.getId(), order.getRestaurantId()));
        }

        @Test
        @DisplayName("sales figures are computed per restaurant")
        void salesAreScoped() {
            var biryaniSales = app.analytics.salesFor(biryaniHouse.getId());
            var burgerSales = app.analytics.salesFor(burgerStation.getId());

            assertNotEquals(biryaniSales.grossRevenue(), burgerSales.grossRevenue(),
                    "two different restaurants should not report the same revenue by accident");
            assertTrue(biryaniSales.totalOrders() > 0);
        }

        @Test
        @DisplayName("reviews are scoped to the restaurant they are about")
        void reviewsAreScoped() {
            app.reviews.reviewsOfRestaurant(biryaniHouse.getId()).forEach(review ->
                    assertEquals(biryaniHouse.getId(), review.getTargetId()));
        }
    }
}
