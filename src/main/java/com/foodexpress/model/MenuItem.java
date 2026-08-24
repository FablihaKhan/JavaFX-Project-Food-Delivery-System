package com.foodexpress.model;

import java.math.BigDecimal;
import java.util.Objects;

import com.foodexpress.util.MoneyUtil;

/**
 * A single dish on a restaurant's menu.
 *
 * <p>The price here is the live price. Once an order is placed, the name and price are copied
 * into an {@link OrderItem} so later menu edits never rewrite order history.</p>
 */
public class MenuItem {

    private final long id;
    private final long restaurantId;
    private long categoryId;
    private String name;
    private String description;
    private BigDecimal price;
    private boolean available;
    private boolean vegetarian;
    private boolean spicy;
    private boolean popular;
    private String glyph;
    private int preparationMinutes;
    private int timesOrdered;

    public MenuItem(long id, long restaurantId, long categoryId, String name,
                    String description, BigDecimal price) {
        this.id = id;
        this.restaurantId = restaurantId;
        this.categoryId = categoryId;
        this.name = name;
        this.description = description == null ? "" : description;
        this.price = MoneyUtil.normalize(price);
        this.available = true;
        this.vegetarian = false;
        this.spicy = false;
        this.popular = false;
        this.glyph = "🍽";
        this.preparationMinutes = 15;
        this.timesOrdered = 0;
    }

    public long getId() {
        return id;
    }

    public long getRestaurantId() {
        return restaurantId;
    }

    public long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(long categoryId) {
        this.categoryId = categoryId;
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

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = MoneyUtil.normalize(price);
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public boolean isVegetarian() {
        return vegetarian;
    }

    public void setVegetarian(boolean vegetarian) {
        this.vegetarian = vegetarian;
    }

    public boolean isSpicy() {
        return spicy;
    }

    public void setSpicy(boolean spicy) {
        this.spicy = spicy;
    }

    public boolean isPopular() {
        return popular;
    }

    public void setPopular(boolean popular) {
        this.popular = popular;
    }

    public String getGlyph() {
        return glyph;
    }

    public void setGlyph(String glyph) {
        this.glyph = glyph;
    }

    public int getPreparationMinutes() {
        return preparationMinutes;
    }

    public void setPreparationMinutes(int preparationMinutes) {
        this.preparationMinutes = preparationMinutes;
    }

    public int getTimesOrdered() {
        return timesOrdered;
    }

    public void setTimesOrdered(int timesOrdered) {
        this.timesOrdered = timesOrdered;
    }

    public void recordOrdered(int quantity) {
        this.timesOrdered += quantity;
    }

    public String getFormattedPrice() {
        return MoneyUtil.format(price);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof MenuItem item && item.id == this.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return name + " (" + MoneyUtil.format(price) + ")";
    }
}
