package com.foodexpress.model;

import com.foodexpress.model.enums.Role;

/**
 * A manager account bound to exactly one restaurant.
 *
 * <p>{@code restaurantId} is what every ownership check in the service layer compares against,
 * so a manager can never read or mutate another restaurant's data.</p>
 */
public class RestaurantManager extends User {

    private Long restaurantId;

    public RestaurantManager(long id, String fullName, String email, String passwordHash,
                             String phone) {
        super(id, fullName, email, passwordHash, phone, Role.RESTAURANT_MANAGER);
    }

    public Long getRestaurantId() {
        return restaurantId;
    }

    public void setRestaurantId(Long restaurantId) {
        this.restaurantId = restaurantId;
    }

    public boolean manages(long candidateRestaurantId) {
        return restaurantId != null && restaurantId == candidateRestaurantId;
    }
}
