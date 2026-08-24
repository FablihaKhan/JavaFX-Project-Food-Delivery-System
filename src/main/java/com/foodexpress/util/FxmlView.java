package com.foodexpress.util;

import com.foodexpress.model.enums.Role;

/**
 * Registry of every FXML screen in the application.
 *
 * <p>Keeping the paths in one enum means no controller ever hard-codes a resource string, and
 * a mistyped screen becomes a compile error rather than a runtime one.</p>
 */
public enum FxmlView {

    // --- auth -----------------------------------------------------------------
    SPLASH("/com/foodexpress/fxml/auth/Splash.fxml", "FoodExpress"),
    LOGIN("/com/foodexpress/fxml/auth/Login.fxml", "FoodExpress - Sign in"),
    REGISTER("/com/foodexpress/fxml/auth/Register.fxml", "FoodExpress - Create account"),

    // --- shell ----------------------------------------------------------------
    APP_SHELL("/com/foodexpress/fxml/common/AppShell.fxml", "FoodExpress"),

    // --- customer -------------------------------------------------------------
    CUSTOMER_HOME("/com/foodexpress/fxml/customer/Home.fxml", "Home"),
    CUSTOMER_RESTAURANT_DETAILS("/com/foodexpress/fxml/customer/RestaurantDetails.fxml",
            "Restaurant"),
    CUSTOMER_FAVOURITES("/com/foodexpress/fxml/customer/Favourites.fxml", "Favourites"),
    CUSTOMER_CART("/com/foodexpress/fxml/customer/Cart.fxml", "Your cart"),
    CUSTOMER_CHECKOUT("/com/foodexpress/fxml/customer/Checkout.fxml", "Checkout"),
    CUSTOMER_ORDER_SUCCESS("/com/foodexpress/fxml/customer/OrderSuccess.fxml", "Order placed"),
    CUSTOMER_ORDERS("/com/foodexpress/fxml/customer/Orders.fxml", "Your orders"),
    CUSTOMER_ORDER_DETAILS("/com/foodexpress/fxml/customer/OrderDetails.fxml", "Order details"),
    CUSTOMER_REVIEW_DIALOG("/com/foodexpress/fxml/customer/ReviewDialog.fxml", "Leave a review"),
    CUSTOMER_NOTIFICATIONS("/com/foodexpress/fxml/customer/Notifications.fxml", "Notifications"),
    CUSTOMER_PROFILE("/com/foodexpress/fxml/customer/Profile.fxml", "Your profile"),

    // --- restaurant manager ---------------------------------------------------
    RESTAURANT_DASHBOARD("/com/foodexpress/fxml/restaurant/Dashboard.fxml", "Dashboard"),
    RESTAURANT_PROFILE("/com/foodexpress/fxml/restaurant/Profile.fxml", "Restaurant profile"),
    RESTAURANT_MENU("/com/foodexpress/fxml/restaurant/Menu.fxml", "Menu management"),
    RESTAURANT_MENU_ITEM_DIALOG("/com/foodexpress/fxml/restaurant/MenuItemDialog.fxml",
            "Menu item"),
    RESTAURANT_ORDERS("/com/foodexpress/fxml/restaurant/Orders.fxml", "Incoming orders"),
    RESTAURANT_SALES("/com/foodexpress/fxml/restaurant/Sales.fxml", "Sales analytics"),
    RESTAURANT_REVIEWS("/com/foodexpress/fxml/restaurant/Reviews.fxml", "Reviews"),

    // --- rider ----------------------------------------------------------------
    RIDER_DASHBOARD("/com/foodexpress/fxml/rider/Dashboard.fxml", "Dashboard"),
    RIDER_HISTORY("/com/foodexpress/fxml/rider/History.fxml", "Delivery history"),
    RIDER_EARNINGS("/com/foodexpress/fxml/rider/Earnings.fxml", "Earnings"),

    // --- admin ----------------------------------------------------------------
    ADMIN_DASHBOARD("/com/foodexpress/fxml/admin/Dashboard.fxml", "Dashboard"),
    ADMIN_USERS("/com/foodexpress/fxml/admin/Users.fxml", "User management"),
    ADMIN_RESTAURANTS("/com/foodexpress/fxml/admin/Restaurants.fxml", "Restaurant management"),
    ADMIN_RIDERS("/com/foodexpress/fxml/admin/Riders.fxml", "Rider management"),
    ADMIN_ORDERS("/com/foodexpress/fxml/admin/Orders.fxml", "Order monitoring"),
    ADMIN_ASSIGNMENT("/com/foodexpress/fxml/admin/Assignment.fxml", "Rider assignment"),
    ADMIN_COUPONS("/com/foodexpress/fxml/admin/Coupons.fxml", "Coupon management"),
    ADMIN_COUPON_DIALOG("/com/foodexpress/fxml/admin/CouponDialog.fxml", "Coupon"),
    ADMIN_COMPLAINTS("/com/foodexpress/fxml/admin/Complaints.fxml", "Complaints"),
    ADMIN_ANALYTICS("/com/foodexpress/fxml/admin/Analytics.fxml", "Analytics");

    private final String path;
    private final String title;

    FxmlView(String path, String title) {
        this.path = path;
        this.title = title;
    }

    public String getPath() {
        return path;
    }

    public String getTitle() {
        return title;
    }

    /** The landing screen for a role, used for routing straight after sign-in. */
    public static FxmlView dashboardFor(Role role) {
        return switch (role) {
            case CUSTOMER -> CUSTOMER_HOME;
            case RESTAURANT_MANAGER -> RESTAURANT_DASHBOARD;
            case RIDER -> RIDER_DASHBOARD;
            case ADMIN -> ADMIN_DASHBOARD;
        };
    }
}
