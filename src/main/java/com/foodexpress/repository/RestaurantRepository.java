package com.foodexpress.repository;

import java.util.List;
import java.util.Optional;

import com.foodexpress.model.Restaurant;

import javafx.collections.ObservableList;

/** Storage contract for restaurants. */
public interface RestaurantRepository extends CrudRepository<Restaurant> {

    /** The single restaurant a manager account owns, if any. */
    Optional<Restaurant> findByManagerId(long managerId);

    List<Restaurant> findByCategory(String cuisineCategory);

    /** Case-insensitive match on name, cuisine or area. */
    List<Restaurant> search(String query);

    /** Only approved restaurants are ever shown to a customer. */
    List<Restaurant> findApproved();

    /** Distinct cuisine categories present in the data, for the filter chips. */
    List<String> findAllCategories();

    /** Read-only observable view for the admin's restaurant table. */
    ObservableList<Restaurant> observableRestaurants();
}
