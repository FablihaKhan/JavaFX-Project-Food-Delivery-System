package com.foodexpress;

import com.foodexpress.model.Customer;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.service.AdminService;
import com.foodexpress.service.AnalyticsService;
import com.foodexpress.service.AuthService;
import com.foodexpress.service.CartService;
import com.foodexpress.service.CheckoutService;
import com.foodexpress.service.CouponService;
import com.foodexpress.service.MenuService;
import com.foodexpress.service.NotificationService;
import com.foodexpress.service.OrderService;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.service.ReviewService;
import com.foodexpress.service.RiderService;
import com.foodexpress.session.SessionManager;

/**
 * A fully wired service layer over a fresh {@link TestFixture}.
 *
 * <p>Mirrors what {@code AppConfig} builds at runtime, minus JavaFX, so a service test
 * exercises the same object graph the application uses.</p>
 */
public final class ServiceFixture {

    public final TestFixture data;

    public final SessionManager session;
    public final AuthService auth;
    public final RestaurantService restaurants;
    public final MenuService menus;
    public final CouponService coupons;
    public final CartService carts;
    public final NotificationService notifications;
    public final OrderService orders;
    public final CheckoutService checkout;
    public final ReviewService reviews;
    public final AnalyticsService analytics;
    public final RiderService riderService;
    public final AdminService adminService;

    public ServiceFixture() {
        this.data = TestFixture.loaded();

        this.session = new SessionManager();
        this.auth = new AuthService(data.users, data.notifications, session, data.ids);
        this.restaurants = new RestaurantService(data.restaurants, data.users);
        this.menus = new MenuService(data.menus, data.restaurants, data.ids);
        this.coupons = new CouponService(data.coupons, data.ids);
        this.carts = new CartService(restaurants, menus, coupons);
        this.notifications =
                new NotificationService(data.notifications, data.restaurants, data.ids);
        this.orders = new OrderService(data.orders, data.restaurants, notifications, data.ids);
        this.checkout = new CheckoutService(carts, coupons, restaurants, notifications,
                data.orders, data.menus, data.ids);
        this.reviews = new ReviewService(data.reviews, data.orders, data.restaurants,
                data.riders, notifications, data.ids);
        this.analytics = new AnalyticsService(data.orders, data.restaurants, data.users,
                data.riders, data.reviews, data.store);
        this.riderService =
                new RiderService(data.riders, data.orders, orders, data.ids);
        this.adminService = new AdminService(data.users, data.restaurants, data.riders,
                orders, riderService, notifications, data.store, data.resetter, carts,
                data.ids);
    }

    // --- convenience lookups for the demo entities used across tests -----------

    public Customer customer() {
        return (Customer) data.users.findByEmail("customer@foodexpress.com").orElseThrow();
    }

    public Customer customer(String email) {
        return (Customer) data.users.findByEmail(email).orElseThrow();
    }

    public User manager() {
        return data.users.findByEmail("manager@foodexpress.com").orElseThrow();
    }

    public User managerOf(Restaurant restaurant) {
        return data.users.findById(restaurant.getManagerId()).orElseThrow();
    }

    public Rider rider() {
        return data.riders.findAll().stream()
                .filter(r -> r.getEmail().equals("rider@foodexpress.com"))
                .findFirst().orElseThrow();
    }

    public Rider secondRider() {
        return data.riders.findAll().stream()
                .filter(r -> r.getEmail().equals("rider2@foodexpress.com"))
                .findFirst().orElseThrow();
    }

    public User admin() {
        return data.users.findByEmail("admin@foodexpress.com").orElseThrow();
    }

    public Restaurant restaurant(String name) {
        return data.restaurants.findAll().stream()
                .filter(r -> r.getName().equals(name)).findFirst().orElseThrow();
    }

    public Restaurant biryaniHouse() {
        return restaurant("Dhaka Biryani House");
    }

    public Restaurant burgerStation() {
        return restaurant("Burger Station");
    }

    public MenuItem item(Restaurant restaurant, String name) {
        return data.menus.findByRestaurantId(restaurant.getId()).stream()
                .filter(menuItem -> menuItem.getName().equals(name))
                .findFirst().orElseThrow();
    }

    public MenuItem kacchi() {
        return item(biryaniHouse(), "Kacchi Biryani");
    }

    public MenuItem borhani() {
        return item(biryaniHouse(), "Borhani");
    }

    public MenuItem beefBurger() {
        return item(burgerStation(), "Classic Beef Burger");
    }
}
