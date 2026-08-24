package com.foodexpress.model;

import java.util.Objects;

/**
 * A named section of a restaurant's menu, for example "Biryani" or "Beverages".
 */
public class MenuCategory {

    private final long id;
    private final long restaurantId;
    private String name;
    private String description;
    private int displayOrder;
    private boolean active;

    public MenuCategory(long id, long restaurantId, String name, int displayOrder) {
        this.id = id;
        this.restaurantId = restaurantId;
        this.name = name;
        this.description = "";
        this.displayOrder = displayOrder;
        this.active = true;
    }

    public long getId() {
        return id;
    }

    public long getRestaurantId() {
        return restaurantId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof MenuCategory category && category.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return name;
    }
}
