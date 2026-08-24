package com.foodexpress.data;

import java.util.LinkedHashMap;
import java.util.Map;

import com.foodexpress.model.Complaint;
import com.foodexpress.model.Coupon;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Notification;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Review;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * The single place every byte of application data lives during a run.
 *
 * <p>For each entity family there is a {@code Map<Long, Entity>} for identity lookup and an
 * {@link ObservableList} that the UI observes. The repository implementations are the only
 * code that writes to both, in one method each, so the two can never drift apart.</p>
 *
 * <p>Nothing here touches a file, a socket or a database. Closing the application discards
 * everything.</p>
 */
public class DemoDataStore {

    // --- identity maps --------------------------------------------------------

    private final Map<Long, User> users = new LinkedHashMap<>();
    private final Map<Long, Restaurant> restaurants = new LinkedHashMap<>();
    private final Map<Long, MenuCategory> menuCategories = new LinkedHashMap<>();
    private final Map<Long, MenuItem> menuItems = new LinkedHashMap<>();
    private final Map<Long, Order> orders = new LinkedHashMap<>();
    private final Map<Long, Rider> riders = new LinkedHashMap<>();
    private final Map<Long, DeliveryAssignment> assignments = new LinkedHashMap<>();
    private final Map<Long, Coupon> coupons = new LinkedHashMap<>();
    private final Map<Long, Review> reviews = new LinkedHashMap<>();
    private final Map<Long, Notification> notifications = new LinkedHashMap<>();
    private final Map<Long, Complaint> complaints = new LinkedHashMap<>();

    // --- observable mirrors ---------------------------------------------------

    private final ObservableList<User> userList = FXCollections.observableArrayList();
    private final ObservableList<Restaurant> restaurantList = FXCollections.observableArrayList();
    private final ObservableList<MenuCategory> menuCategoryList = FXCollections.observableArrayList();
    private final ObservableList<MenuItem> menuItemList = FXCollections.observableArrayList();
    private final ObservableList<Order> orderList = FXCollections.observableArrayList();
    private final ObservableList<Rider> riderList = FXCollections.observableArrayList();
    private final ObservableList<DeliveryAssignment> assignmentList = FXCollections.observableArrayList();
    private final ObservableList<Coupon> couponList = FXCollections.observableArrayList();
    private final ObservableList<Review> reviewList = FXCollections.observableArrayList();
    private final ObservableList<Notification> notificationList = FXCollections.observableArrayList();
    private final ObservableList<Complaint> complaintList = FXCollections.observableArrayList();

    // --- read-only views handed to the UI -------------------------------------
    //
    // Each view is built once and reused, so a screen that binds to it keeps the same
    // instance for the lifetime of the run, including across a demo-data reset.

    private final ObservableList<User> userView =
            FXCollections.unmodifiableObservableList(userList);
    private final ObservableList<Restaurant> restaurantView =
            FXCollections.unmodifiableObservableList(restaurantList);
    private final ObservableList<MenuCategory> menuCategoryView =
            FXCollections.unmodifiableObservableList(menuCategoryList);
    private final ObservableList<MenuItem> menuItemView =
            FXCollections.unmodifiableObservableList(menuItemList);
    private final ObservableList<Order> orderView =
            FXCollections.unmodifiableObservableList(orderList);
    private final ObservableList<Rider> riderView =
            FXCollections.unmodifiableObservableList(riderList);
    private final ObservableList<DeliveryAssignment> assignmentView =
            FXCollections.unmodifiableObservableList(assignmentList);
    private final ObservableList<Coupon> couponView =
            FXCollections.unmodifiableObservableList(couponList);
    private final ObservableList<Review> reviewView =
            FXCollections.unmodifiableObservableList(reviewList);
    private final ObservableList<Notification> notificationView =
            FXCollections.unmodifiableObservableList(notificationList);
    private final ObservableList<Complaint> complaintView =
            FXCollections.unmodifiableObservableList(complaintList);

    // --- accessors ------------------------------------------------------------
    //
    // The xxxList() accessors are the writable mirrors used by the repository
    // implementations; xxxView() is the read-only version handed further out.

    public Map<Long, User> users() {
        return users;
    }

    public ObservableList<User> userList() {
        return userList;
    }

    public ObservableList<User> userView() {
        return userView;
    }

    public Map<Long, Restaurant> restaurants() {
        return restaurants;
    }

    public ObservableList<Restaurant> restaurantList() {
        return restaurantList;
    }

    public ObservableList<Restaurant> restaurantView() {
        return restaurantView;
    }

    public Map<Long, MenuCategory> menuCategories() {
        return menuCategories;
    }

    public ObservableList<MenuCategory> menuCategoryList() {
        return menuCategoryList;
    }

    public ObservableList<MenuCategory> menuCategoryView() {
        return menuCategoryView;
    }

    public Map<Long, MenuItem> menuItems() {
        return menuItems;
    }

    public ObservableList<MenuItem> menuItemList() {
        return menuItemList;
    }

    public ObservableList<MenuItem> menuItemView() {
        return menuItemView;
    }

    public Map<Long, Order> orders() {
        return orders;
    }

    public ObservableList<Order> orderList() {
        return orderList;
    }

    public ObservableList<Order> orderView() {
        return orderView;
    }

    public Map<Long, Rider> riders() {
        return riders;
    }

    public ObservableList<Rider> riderList() {
        return riderList;
    }

    public ObservableList<Rider> riderView() {
        return riderView;
    }

    public Map<Long, DeliveryAssignment> assignments() {
        return assignments;
    }

    public ObservableList<DeliveryAssignment> assignmentList() {
        return assignmentList;
    }

    public ObservableList<DeliveryAssignment> assignmentView() {
        return assignmentView;
    }

    public Map<Long, Coupon> coupons() {
        return coupons;
    }

    public ObservableList<Coupon> couponList() {
        return couponList;
    }

    public ObservableList<Coupon> couponView() {
        return couponView;
    }

    public Map<Long, Review> reviews() {
        return reviews;
    }

    public ObservableList<Review> reviewList() {
        return reviewList;
    }

    public ObservableList<Review> reviewView() {
        return reviewView;
    }

    public Map<Long, Notification> notifications() {
        return notifications;
    }

    public ObservableList<Notification> notificationList() {
        return notificationList;
    }

    public ObservableList<Notification> notificationView() {
        return notificationView;
    }

    public Map<Long, Complaint> complaints() {
        return complaints;
    }

    public ObservableList<Complaint> complaintList() {
        return complaintList;
    }

    public ObservableList<Complaint> complaintView() {
        return complaintView;
    }

    /**
     * Empties every collection.
     *
     * <p>The {@link ObservableList} instances are cleared rather than replaced, so screens that
     * are already bound to them survive a demo-data reset and refresh themselves.</p>
     */
    public void clearAll() {
        users.clear();
        restaurants.clear();
        menuCategories.clear();
        menuItems.clear();
        orders.clear();
        riders.clear();
        assignments.clear();
        coupons.clear();
        reviews.clear();
        notifications.clear();
        complaints.clear();

        userList.clear();
        restaurantList.clear();
        menuCategoryList.clear();
        menuItemList.clear();
        orderList.clear();
        riderList.clear();
        assignmentList.clear();
        couponList.clear();
        reviewList.clear();
        notificationList.clear();
        complaintList.clear();
    }
}
