package com.foodexpress.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.repository.MenuItemRepository;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.validation.Validators;

/**
 * Reading and editing a restaurant's menu.
 *
 * <p>Every write checks that the caller's restaurant owns the item, so a manager can never
 * touch another restaurant's menu even if a screen were to pass the wrong id.</p>
 */
public class MenuService {

    /** One menu category together with the items inside it, ready for the UI to render. */
    public record MenuSection(MenuCategory category, List<MenuItem> items) {

        public boolean isEmpty() {
            return items.isEmpty();
        }

        public int itemCount() {
            return items.size();
        }
    }

    private final MenuItemRepository menus;
    private final RestaurantRepository restaurants;
    private final IdGenerator ids;

    public MenuService(MenuItemRepository menus, RestaurantRepository restaurants,
                       IdGenerator ids) {
        this.menus = menus;
        this.restaurants = restaurants;
        this.ids = ids;
    }

    // =========================================================================
    // Reading
    // =========================================================================

    /** A restaurant's menu grouped into its categories, as a customer sees it. */
    public List<MenuSection> customerMenu(long restaurantId) {
        return sections(restaurantId, true);
    }

    /** A restaurant's full menu including unavailable items, as its manager sees it. */
    public List<MenuSection> managerMenu(long restaurantId) {
        return sections(restaurantId, false);
    }

    private List<MenuSection> sections(long restaurantId, boolean availableOnly) {
        List<MenuSection> sections = new ArrayList<>();
        for (MenuCategory category : menus.findCategoriesByRestaurantId(restaurantId)) {
            List<MenuItem> items = menus.findByCategoryId(category.getId()).stream()
                    .filter(item -> !availableOnly || item.isAvailable())
                    .sorted(Comparator.comparing(MenuItem::getName))
                    .toList();
            if (!availableOnly || !items.isEmpty()) {
                sections.add(new MenuSection(category, items));
            }
        }
        return List.copyOf(sections);
    }

    public List<MenuCategory> categoriesOf(long restaurantId) {
        return menus.findCategoriesByRestaurantId(restaurantId);
    }

    public List<MenuItem> itemsOf(long restaurantId) {
        return menus.findByRestaurantId(restaurantId);
    }

    public MenuItem requireItem(long menuItemId) {
        return menus.findById(menuItemId).orElseThrow(
                () -> new NotFoundException("That menu item is no longer on the menu."));
    }

    public MenuCategory requireCategory(long categoryId) {
        return menus.findCategoryById(categoryId).orElseThrow(
                () -> new NotFoundException("That menu category no longer exists."));
    }

    /** The most-ordered items of a restaurant, for the "popular" strip and sales summary. */
    public List<MenuItem> mostOrdered(long restaurantId, int limit) {
        return menus.findByRestaurantId(restaurantId).stream()
                .sorted(Comparator.comparingInt(MenuItem::getTimesOrdered).reversed())
                .limit(limit)
                .toList();
    }

    // =========================================================================
    // Categories
    // =========================================================================

    /** Adds a category to the manager's own restaurant. */
    public MenuCategory addCategory(long restaurantId, String name, String description) {
        requireRestaurant(restaurantId);
        String cleanName = Validators.requireText(name, "Category name", 2, 40);

        boolean duplicate = menus.findCategoriesByRestaurantId(restaurantId).stream()
                .anyMatch(category -> category.getName().equalsIgnoreCase(cleanName));
        if (duplicate) {
            throw new BusinessRuleException(
                    "This menu already has a category called \"" + cleanName + "\".");
        }

        int nextOrder = menus.findCategoriesByRestaurantId(restaurantId).size() + 1;
        MenuCategory category = new MenuCategory(ids.next(Sequence.MENU_CATEGORY), restaurantId,
                cleanName, nextOrder);
        category.setDescription(description);
        return menus.saveCategory(category);
    }

    /** Renames a category, checking it belongs to the given restaurant. */
    public MenuCategory renameCategory(long restaurantId, long categoryId, String name,
                                       String description) {
        MenuCategory category = requireOwnedCategory(restaurantId, categoryId);
        category.setName(Validators.requireText(name, "Category name", 2, 40));
        category.setDescription(description);
        return menus.saveCategory(category);
    }

    /**
     * Removes a category and the items inside it.
     *
     * @return how many menu items were removed with it
     */
    public int removeCategory(long restaurantId, long categoryId) {
        requireOwnedCategory(restaurantId, categoryId);
        int itemCount = menus.findByCategoryId(categoryId).size();
        menus.deleteCategory(categoryId);
        return itemCount;
    }

    // =========================================================================
    // Items
    // =========================================================================

    /** Adds an item to the manager's own restaurant. */
    public MenuItem addItem(long restaurantId, long categoryId, String name, String description,
                            BigDecimal price, String glyph, boolean vegetarian, boolean spicy,
                            boolean available) {
        requireRestaurant(restaurantId);
        requireOwnedCategory(restaurantId, categoryId);

        MenuItem item = new MenuItem(ids.next(Sequence.MENU_ITEM), restaurantId, categoryId,
                Validators.requireText(name, "Item name", 2, 60),
                description,
                Validators.requirePositiveAmount(MoneyUtil.normalize(price), "Price"));
        item.setGlyph(glyph == null || glyph.isBlank() ? "🍽" : glyph.trim());
        item.setVegetarian(vegetarian);
        item.setSpicy(spicy);
        item.setAvailable(available);
        return menus.save(item);
    }

    /** Edits an item that belongs to the given restaurant. */
    public MenuItem updateItem(long restaurantId, long menuItemId, long categoryId, String name,
                               String description, BigDecimal price, String glyph,
                               boolean vegetarian, boolean spicy, boolean available) {
        MenuItem item = requireOwnedItem(restaurantId, menuItemId);
        requireOwnedCategory(restaurantId, categoryId);

        item.setCategoryId(categoryId);
        item.setName(Validators.requireText(name, "Item name", 2, 60));
        item.setDescription(description);
        item.setPrice(Validators.requirePositiveAmount(MoneyUtil.normalize(price), "Price"));
        item.setGlyph(glyph == null || glyph.isBlank() ? "🍽" : glyph.trim());
        item.setVegetarian(vegetarian);
        item.setSpicy(spicy);
        item.setAvailable(available);
        return menus.save(item);
    }

    /** Removes an item from the given restaurant's menu. */
    public void removeItem(long restaurantId, long menuItemId) {
        MenuItem item = requireOwnedItem(restaurantId, menuItemId);
        menus.deleteById(item.getId());
    }

    /**
     * Flips an item between available and unavailable.
     *
     * @return the item's availability after the call
     */
    public boolean toggleAvailability(long restaurantId, long menuItemId) {
        MenuItem item = requireOwnedItem(restaurantId, menuItemId);
        item.setAvailable(!item.isAvailable());
        menus.save(item);
        return item.isAvailable();
    }

    // =========================================================================
    // Ownership guards
    // =========================================================================

    private void requireRestaurant(long restaurantId) {
        if (restaurants.findById(restaurantId).isEmpty()) {
            throw new NotFoundException("That restaurant no longer exists.");
        }
    }

    /** Fails unless the item is on the given restaurant's menu. */
    private MenuItem requireOwnedItem(long restaurantId, long menuItemId) {
        MenuItem item = requireItem(menuItemId);
        if (item.getRestaurantId() != restaurantId) {
            throw new BusinessRuleException(
                    "This menu item belongs to another restaurant and cannot be changed here.");
        }
        return item;
    }

    /** Fails unless the category is part of the given restaurant's menu. */
    private MenuCategory requireOwnedCategory(long restaurantId, long categoryId) {
        MenuCategory category = requireCategory(categoryId);
        if (category.getRestaurantId() != restaurantId) {
            throw new BusinessRuleException(
                    "This menu category belongs to another restaurant and cannot be changed here.");
        }
        return category;
    }
}
