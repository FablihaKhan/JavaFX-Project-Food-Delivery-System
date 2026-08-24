package com.foodexpress.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

import com.foodexpress.model.enums.RestaurantApprovalStatus;
import com.foodexpress.util.MoneyUtil;

/**
 * A restaurant on the platform.
 *
 * <p>Three flags decide whether a customer can order: the admin's {@link
 * RestaurantApprovalStatus}, the manager's open/closed toggle, and whether the menu has any
 * available item. {@link #isAcceptingOrders()} combines the first two.</p>
 */
public class Restaurant {

    private final long id;
    private String name;
    private String description;
    private String cuisineCategory;
    private String area;
    private String city;
    private String phone;
    private String bannerColor;
    private String glyph;
    private Long managerId;

    private boolean open;
    private RestaurantApprovalStatus approvalStatus;

    private BigDecimal deliveryFee;
    private BigDecimal minimumOrder;
    private int preparationMinutes;
    private int deliveryMinutes;

    private double rating;
    private int ratingCount;
    private final LocalDateTime createdAt;

    public Restaurant(long id, String name, String cuisineCategory, String area, String city) {
        this.id = id;
        this.name = name;
        this.cuisineCategory = cuisineCategory;
        this.area = area;
        this.city = city;
        this.description = "";
        this.phone = "";
        this.bannerColor = "#E23744";
        this.glyph = "🍽";
        this.open = true;
        this.approvalStatus = RestaurantApprovalStatus.APPROVED;
        this.deliveryFee = MoneyUtil.of(60);
        this.minimumOrder = MoneyUtil.of(200);
        this.preparationMinutes = 20;
        this.deliveryMinutes = 25;
        this.rating = 0.0;
        this.ratingCount = 0;
        this.createdAt = LocalDateTime.now();
    }

    public long getId() {
        return id;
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

    public String getCuisineCategory() {
        return cuisineCategory;
    }

    public void setCuisineCategory(String cuisineCategory) {
        this.cuisineCategory = cuisineCategory;
    }

    public String getArea() {
        return area;
    }

    public void setArea(String area) {
        this.area = area;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getBannerColor() {
        return bannerColor;
    }

    public void setBannerColor(String bannerColor) {
        this.bannerColor = bannerColor;
    }

    public String getGlyph() {
        return glyph;
    }

    public void setGlyph(String glyph) {
        this.glyph = glyph;
    }

    public Long getManagerId() {
        return managerId;
    }

    public void setManagerId(Long managerId) {
        this.managerId = managerId;
    }

    public boolean isOpen() {
        return open;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }

    public RestaurantApprovalStatus getApprovalStatus() {
        return approvalStatus;
    }

    public void setApprovalStatus(RestaurantApprovalStatus approvalStatus) {
        this.approvalStatus = approvalStatus;
    }

    public boolean isApproved() {
        return approvalStatus == RestaurantApprovalStatus.APPROVED;
    }

    /** A customer may place an order only when the restaurant is approved and open. */
    public boolean isAcceptingOrders() {
        return isApproved() && open;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public void setDeliveryFee(BigDecimal deliveryFee) {
        this.deliveryFee = MoneyUtil.normalize(deliveryFee);
    }

    public BigDecimal getMinimumOrder() {
        return minimumOrder;
    }

    public void setMinimumOrder(BigDecimal minimumOrder) {
        this.minimumOrder = MoneyUtil.normalize(minimumOrder);
    }

    public int getPreparationMinutes() {
        return preparationMinutes;
    }

    public void setPreparationMinutes(int preparationMinutes) {
        this.preparationMinutes = preparationMinutes;
    }

    public int getDeliveryMinutes() {
        return deliveryMinutes;
    }

    public void setDeliveryMinutes(int deliveryMinutes) {
        this.deliveryMinutes = deliveryMinutes;
    }

    /** Total time quoted to the customer: kitchen time plus travel time. */
    public int getEstimatedMinutes() {
        return preparationMinutes + deliveryMinutes;
    }

    public double getRating() {
        return rating;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public void setRating(double rating, int ratingCount) {
        this.rating = rating;
        this.ratingCount = ratingCount;
    }

    /** Folds a new star rating into the running average. */
    public void registerRating(int stars) {
        double total = rating * ratingCount + stars;
        ratingCount++;
        rating = Math.round((total / ratingCount) * 10.0) / 10.0;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getLocationLabel() {
        return area + ", " + city;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Restaurant restaurant && restaurant.id == this.id;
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
