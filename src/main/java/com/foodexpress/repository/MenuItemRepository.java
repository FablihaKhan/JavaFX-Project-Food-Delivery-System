package com.foodexpress.repository;

import java.util.List;
import java.util.Optional;

import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;

import javafx.collections.ObservableList;

/**
 * Storage contract for menus.
 *
 * <p>Menu categories live here too rather than in their own repository: they exist only as
 * the grouping of a restaurant's items and are always loaded together with them.</p>
 */
public interface MenuItemRepository extends CrudRepository<MenuItem> {

    List<MenuItem> findByRestaurantId(long restaurantId);

    List<MenuItem> findByCategoryId(long categoryId);

    /** Only items a customer can actually order right now. */
    List<MenuItem> findAvailableByRestaurantId(long restaurantId);

    ObservableList<MenuItem> observableItems();

    // --- categories -----------------------------------------------------------

    MenuCategory saveCategory(MenuCategory category);

    Optional<MenuCategory> findCategoryById(long categoryId);

    /** Categories of one restaurant, ordered by their display order. */
    List<MenuCategory> findCategoriesByRestaurantId(long restaurantId);

    /** @return {@code true} when the category existed and was removed */
    boolean deleteCategory(long categoryId);

    ObservableList<MenuCategory> observableCategories();
}
