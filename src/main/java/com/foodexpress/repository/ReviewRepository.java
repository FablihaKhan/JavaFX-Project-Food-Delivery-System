package com.foodexpress.repository;

import java.util.List;

import com.foodexpress.model.Review;
import com.foodexpress.model.enums.ReviewTarget;

import javafx.collections.ObservableList;

/** Storage contract for restaurant and rider reviews. */
public interface ReviewRepository extends CrudRepository<Review> {

    /** Reviews about one restaurant, newest first. */
    List<Review> findByRestaurantId(long restaurantId);

    /** Reviews about one rider, newest first. */
    List<Review> findByRiderId(long riderId);

    List<Review> findByOrderId(long orderId);

    List<Review> findByCustomerId(long customerId);

    /**
     * Enforcement helper for the rule that an order accepts at most one review of each target.
     */
    boolean existsForOrderAndTarget(long orderId, ReviewTarget target);

    ObservableList<Review> observableReviews();
}
