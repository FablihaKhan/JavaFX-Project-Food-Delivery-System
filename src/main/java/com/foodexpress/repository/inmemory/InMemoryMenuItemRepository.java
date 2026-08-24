package com.foodexpress.repository.inmemory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.foodexpress.data.DemoDataStore;
import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.repository.MenuItemRepository;

import javafx.collections.ObservableList;

/**
 * In-memory menu storage backed by {@link DemoDataStore}.
 *
 * <p>Handles both menu items and the categories that group them, since a category has no
 * meaning outside its restaurant's menu.</p>
 */
public class InMemoryMenuItemRepository extends AbstractInMemoryRepository<MenuItem>
        implements MenuItemRepository {

    private final DemoDataStore store;

    public InMemoryMenuItemRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    protected Map<Long, MenuItem> entities() {
        return store.menuItems();
    }

    @Override
    protected ObservableList<MenuItem> entityList() {
        return store.menuItemList();
    }

    @Override
    protected long idOf(MenuItem item) {
        return item.getId();
    }

    @Override
    public List<MenuItem> findByRestaurantId(long restaurantId) {
        return filter(item -> item.getRestaurantId() == restaurantId);
    }

    @Override
    public List<MenuItem> findByCategoryId(long categoryId) {
        return filter(item -> item.getCategoryId() == categoryId);
    }

    @Override
    public List<MenuItem> findAvailableByRestaurantId(long restaurantId) {
        return filter(item -> item.getRestaurantId() == restaurantId && item.isAvailable());
    }

    @Override
    public ObservableList<MenuItem> observableItems() {
        return store.menuItemView();
    }

    /**
     * Removing a category also removes its items, so no item is ever left pointing at a
     * category that no longer exists.
     */
    @Override
    public boolean deleteCategory(long categoryId) {
        MenuCategory removed = store.menuCategories().remove(categoryId);
        if (removed == null) {
            return false;
        }
        store.menuCategoryList().remove(removed);

        List<MenuItem> orphans = findByCategoryId(categoryId);
        for (MenuItem item : orphans) {
            deleteById(item.getId());
        }
        return true;
    }

    @Override
    public MenuCategory saveCategory(MenuCategory category) {
        MenuCategory previous = store.menuCategories().put(category.getId(), category);
        if (previous == null) {
            store.menuCategoryList().add(category);
            return category;
        }
        int index = store.menuCategoryList().indexOf(previous);
        if (index >= 0) {
            store.menuCategoryList().set(index, category);
        } else {
            store.menuCategoryList().add(category);
        }
        return category;
    }

    @Override
    public Optional<MenuCategory> findCategoryById(long categoryId) {
        return Optional.ofNullable(store.menuCategories().get(categoryId));
    }

    @Override
    public List<MenuCategory> findCategoriesByRestaurantId(long restaurantId) {
        return store.menuCategories().values().stream()
                .filter(category -> category.getRestaurantId() == restaurantId)
                .sorted(Comparator.comparingInt(MenuCategory::getDisplayOrder)
                        .thenComparing(MenuCategory::getName))
                .toList();
    }

    @Override
    public ObservableList<MenuCategory> observableCategories() {
        return store.menuCategoryView();
    }

    @Override
    public void clear() {
        super.clear();
        store.menuCategories().clear();
        store.menuCategoryList().clear();
    }
}
