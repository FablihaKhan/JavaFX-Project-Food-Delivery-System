package com.foodexpress.repository.inmemory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.foodexpress.data.DemoDataStore;
import com.foodexpress.model.Restaurant;
import com.foodexpress.repository.RestaurantRepository;

import javafx.collections.ObservableList;

/** In-memory restaurant storage backed by {@link DemoDataStore}. */
public class InMemoryRestaurantRepository extends AbstractInMemoryRepository<Restaurant>
        implements RestaurantRepository {

    private final DemoDataStore store;

    public InMemoryRestaurantRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    protected Map<Long, Restaurant> entities() {
        return store.restaurants();
    }

    @Override
    protected ObservableList<Restaurant> entityList() {
        return store.restaurantList();
    }

    @Override
    protected long idOf(Restaurant restaurant) {
        return restaurant.getId();
    }

    @Override
    public Optional<Restaurant> findByManagerId(long managerId) {
        return stream()
                .filter(r -> r.getManagerId() != null && r.getManagerId() == managerId)
                .findFirst();
    }

    @Override
    public List<Restaurant> findByCategory(String cuisineCategory) {
        if (cuisineCategory == null || cuisineCategory.isBlank()) {
            return findAll();
        }
        return filter(r -> cuisineCategory.equalsIgnoreCase(r.getCuisineCategory()));
    }

    @Override
    public List<Restaurant> search(String query) {
        if (query == null || query.isBlank()) {
            return findAll();
        }
        String needle = query.trim().toLowerCase();
        return filter(r -> contains(r.getName(), needle)
                || contains(r.getCuisineCategory(), needle)
                || contains(r.getArea(), needle)
                || contains(r.getDescription(), needle));
    }

    @Override
    public List<Restaurant> findApproved() {
        return filter(Restaurant::isApproved);
    }

    @Override
    public List<String> findAllCategories() {
        return stream()
                .map(Restaurant::getCuisineCategory)
                .filter(category -> category != null && !category.isBlank())
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    @Override
    public ObservableList<Restaurant> observableRestaurants() {
        return store.restaurantView();
    }

    private static boolean contains(String value, String lowercaseNeedle) {
        return value != null && value.toLowerCase().contains(lowercaseNeedle);
    }
}
