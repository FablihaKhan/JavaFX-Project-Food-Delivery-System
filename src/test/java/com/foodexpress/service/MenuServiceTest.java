package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.foodexpress.TestFixture;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.service.MenuService.MenuSection;
import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("MenuService - reading and editing a menu")
class MenuServiceTest {

    private TestFixture fixture;
    private MenuService service;
    private Restaurant biryaniHouse;
    private Restaurant burgerStation;

    @BeforeEach
    void setUp() {
        fixture = TestFixture.loaded();
        service = new MenuService(fixture.menus, fixture.restaurants, fixture.ids);
        biryaniHouse = restaurantByName("Dhaka Biryani House");
        burgerStation = restaurantByName("Burger Station");
    }

    private Restaurant restaurantByName(String name) {
        return fixture.restaurants.findAll().stream()
                .filter(r -> r.getName().equals(name)).findFirst().orElseThrow();
    }

    @Nested
    @DisplayName("reading")
    class Reading {

        @Test
        @DisplayName("the customer menu is grouped into categories in display order")
        void customerMenuIsGrouped() {
            List<MenuSection> sections = service.customerMenu(biryaniHouse.getId());

            assertFalse(sections.isEmpty());
            for (int i = 1; i < sections.size(); i++) {
                assertTrue(sections.get(i - 1).category().getDisplayOrder()
                        <= sections.get(i).category().getDisplayOrder());
            }
        }

        @Test
        @DisplayName("the customer menu hides unavailable items, the manager menu shows them")
        void availabilityDiffersByAudience() {
            MenuItem item = fixture.menus.findByRestaurantId(biryaniHouse.getId()).get(0);
            item.setAvailable(false);
            fixture.menus.save(item);

            assertFalse(containsItem(service.customerMenu(biryaniHouse.getId()), item));
            assertTrue(containsItem(service.managerMenu(biryaniHouse.getId()), item));
        }

        @Test
        @DisplayName("a section whose items are all unavailable disappears from the customer menu")
        void emptySectionsAreHiddenFromCustomers() {
            MenuCategory category = service.categoriesOf(biryaniHouse.getId()).get(0);
            fixture.menus.findByCategoryId(category.getId()).forEach(item -> {
                item.setAvailable(false);
                fixture.menus.save(item);
            });

            boolean present = service.customerMenu(biryaniHouse.getId()).stream()
                    .anyMatch(section -> section.category().equals(category));
            assertFalse(present, "an entirely sold-out section should not be shown");

            assertTrue(service.managerMenu(biryaniHouse.getId()).stream()
                    .anyMatch(section -> section.category().equals(category)));
        }

        @Test
        @DisplayName("a menu only ever contains its own restaurant's items")
        void menuIsScopedToItsRestaurant() {
            for (MenuSection section : service.managerMenu(biryaniHouse.getId())) {
                assertEquals(biryaniHouse.getId(), section.category().getRestaurantId());
                section.items().forEach(item ->
                        assertEquals(biryaniHouse.getId(), item.getRestaurantId()));
            }
        }

        @Test
        @DisplayName("most-ordered items come back highest first")
        void mostOrdered() {
            List<MenuItem> popular = service.mostOrdered(biryaniHouse.getId(), 5);

            assertTrue(popular.size() <= 5);
            for (int i = 1; i < popular.size(); i++) {
                assertTrue(popular.get(i - 1).getTimesOrdered()
                        >= popular.get(i).getTimesOrdered());
            }
        }

        @Test
        @DisplayName("an unknown item or category is reported clearly")
        void unknownIds() {
            assertThrows(NotFoundException.class, () -> service.requireItem(999_999L));
            assertThrows(NotFoundException.class, () -> service.requireCategory(999_999L));
        }

        private boolean containsItem(List<MenuSection> sections, MenuItem item) {
            return sections.stream().anyMatch(section -> section.items().contains(item));
        }
    }

    @Nested
    @DisplayName("editing items")
    class EditingItems {

        @Test
        @DisplayName("an item can be added to the restaurant's own category")
        void addItem() {
            MenuCategory category = service.categoriesOf(biryaniHouse.getId()).get(0);
            long before = fixture.menus.findByRestaurantId(biryaniHouse.getId()).size();

            MenuItem item = service.addItem(biryaniHouse.getId(), category.getId(),
                    "Mutton Kacchi Special", "A larger portion with extra mutton.",
                    MoneyUtil.of(560), "🍛", false, true, true);

            assertEquals(before + 1, fixture.menus.findByRestaurantId(biryaniHouse.getId()).size());
            assertEquals(MoneyUtil.of(560), item.getPrice());
            assertTrue(item.isSpicy());
            assertTrue(item.isAvailable());
        }

        @Test
        @DisplayName("editing changes the live menu")
        void updateItem() {
            MenuItem item = fixture.menus.findByRestaurantId(biryaniHouse.getId()).get(0);

            service.updateItem(biryaniHouse.getId(), item.getId(), item.getCategoryId(),
                    "Renamed Dish", "New description.", MoneyUtil.of(999), "🥘",
                    true, false, false);

            MenuItem reloaded = fixture.menus.findById(item.getId()).orElseThrow();
            assertEquals("Renamed Dish", reloaded.getName());
            assertEquals(MoneyUtil.of(999), reloaded.getPrice());
            assertTrue(reloaded.isVegetarian());
            assertFalse(reloaded.isAvailable());
        }

        @Test
        @DisplayName("removing takes the item off the menu")
        void removeItem() {
            MenuItem item = fixture.menus.findByRestaurantId(biryaniHouse.getId()).get(0);

            service.removeItem(biryaniHouse.getId(), item.getId());

            assertTrue(fixture.menus.findById(item.getId()).isEmpty());
        }

        @Test
        @DisplayName("availability toggles both ways")
        void toggleAvailability() {
            MenuItem item = fixture.menus.findByRestaurantId(biryaniHouse.getId()).get(0);
            boolean initial = item.isAvailable();

            assertEquals(!initial, service.toggleAvailability(biryaniHouse.getId(), item.getId()));
            assertEquals(initial, service.toggleAvailability(biryaniHouse.getId(), item.getId()));
        }

        @Test
        @DisplayName("a blank name or a price of zero is rejected")
        void itemValidation() {
            MenuCategory category = service.categoriesOf(biryaniHouse.getId()).get(0);

            assertThrows(ValidationException.class, () -> service.addItem(biryaniHouse.getId(),
                    category.getId(), "  ", "Description", MoneyUtil.of(100), "🍛",
                    false, false, true));
            assertThrows(ValidationException.class, () -> service.addItem(biryaniHouse.getId(),
                    category.getId(), "Valid Name", "Description", MoneyUtil.ZERO, "🍛",
                    false, false, true));
            assertThrows(ValidationException.class, () -> service.addItem(biryaniHouse.getId(),
                    category.getId(), "Valid Name", "Description", MoneyUtil.of(-50), "🍛",
                    false, false, true));
        }
    }

    @Nested
    @DisplayName("restaurant ownership")
    class Ownership {

        @Test
        @DisplayName("one restaurant cannot edit another restaurant's item")
        void cannotEditAnotherRestaurantsItem() {
            MenuItem theirItem = fixture.menus.findByRestaurantId(burgerStation.getId()).get(0);
            String originalName = theirItem.getName();

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> service.updateItem(biryaniHouse.getId(), theirItem.getId(),
                            theirItem.getCategoryId(), "Hijacked", "", MoneyUtil.of(1),
                            "🍛", false, false, true));

            assertTrue(e.getMessage().contains("another restaurant"), e.getMessage());
            assertEquals(originalName,
                    fixture.menus.findById(theirItem.getId()).orElseThrow().getName());
        }

        @Test
        @DisplayName("one restaurant cannot delete another restaurant's item")
        void cannotDeleteAnotherRestaurantsItem() {
            MenuItem theirItem = fixture.menus.findByRestaurantId(burgerStation.getId()).get(0);

            assertThrows(BusinessRuleException.class,
                    () -> service.removeItem(biryaniHouse.getId(), theirItem.getId()));
            assertTrue(fixture.menus.findById(theirItem.getId()).isPresent());
        }

        @Test
        @DisplayName("one restaurant cannot toggle another restaurant's availability")
        void cannotToggleAnotherRestaurantsItem() {
            MenuItem theirItem = fixture.menus.findByRestaurantId(burgerStation.getId()).get(0);
            boolean before = theirItem.isAvailable();

            assertThrows(BusinessRuleException.class,
                    () -> service.toggleAvailability(biryaniHouse.getId(), theirItem.getId()));
            assertEquals(before,
                    fixture.menus.findById(theirItem.getId()).orElseThrow().isAvailable());
        }

        @Test
        @DisplayName("an item cannot be filed under another restaurant's category")
        void cannotUseAnotherRestaurantsCategory() {
            MenuCategory theirCategory = service.categoriesOf(burgerStation.getId()).get(0);

            assertThrows(BusinessRuleException.class,
                    () -> service.addItem(biryaniHouse.getId(), theirCategory.getId(),
                            "Smuggled Dish", "", MoneyUtil.of(100), "🍛",
                            false, false, true));
        }

        @Test
        @DisplayName("one restaurant cannot rename or delete another's category")
        void cannotTouchAnotherRestaurantsCategory() {
            MenuCategory theirCategory = service.categoriesOf(burgerStation.getId()).get(0);

            assertThrows(BusinessRuleException.class,
                    () -> service.renameCategory(biryaniHouse.getId(), theirCategory.getId(),
                            "Hijacked", ""));
            assertThrows(BusinessRuleException.class,
                    () -> service.removeCategory(biryaniHouse.getId(), theirCategory.getId()));
        }
    }

    @Nested
    @DisplayName("categories")
    class Categories {

        @Test
        @DisplayName("a category can be added, renamed and removed")
        void categoryLifecycle() {
            int before = service.categoriesOf(biryaniHouse.getId()).size();

            MenuCategory category = service.addCategory(biryaniHouse.getId(),
                    "Weekend Specials", "Available Friday to Saturday.");
            assertEquals(before + 1, service.categoriesOf(biryaniHouse.getId()).size());

            service.renameCategory(biryaniHouse.getId(), category.getId(), "Weekend Menu", "");
            assertEquals("Weekend Menu",
                    fixture.menus.findCategoryById(category.getId()).orElseThrow().getName());

            service.removeCategory(biryaniHouse.getId(), category.getId());
            assertEquals(before, service.categoriesOf(biryaniHouse.getId()).size());
        }

        @Test
        @DisplayName("removing a category removes its items and reports how many")
        void removingACategoryRemovesItsItems() {
            MenuCategory category = service.categoriesOf(biryaniHouse.getId()).get(0);
            int itemCount = fixture.menus.findByCategoryId(category.getId()).size();
            long menuSizeBefore = fixture.menus.count();

            int removed = service.removeCategory(biryaniHouse.getId(), category.getId());

            assertEquals(itemCount, removed);
            assertEquals(menuSizeBefore - itemCount, fixture.menus.count());
        }

        @Test
        @DisplayName("a duplicate category name in the same restaurant is refused")
        void duplicateCategoryName() {
            MenuCategory existing = service.categoriesOf(biryaniHouse.getId()).get(0);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> service.addCategory(biryaniHouse.getId(),
                            existing.getName().toUpperCase(), ""));
            assertTrue(e.getMessage().contains("already has a category"), e.getMessage());
        }

        @Test
        @DisplayName("the same category name is fine at a different restaurant")
        void sameNameAtAnotherRestaurantIsFine() {
            MenuCategory existing = service.categoriesOf(biryaniHouse.getId()).get(0);

            MenuCategory added = service.addCategory(burgerStation.getId(),
                    existing.getName(), "");

            assertEquals(burgerStation.getId(), added.getRestaurantId());
        }

        @Test
        @DisplayName("a blank category name is rejected")
        void categoryValidation() {
            assertThrows(ValidationException.class,
                    () -> service.addCategory(biryaniHouse.getId(), " ", ""));
        }
    }
}
