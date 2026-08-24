package com.foodexpress;

import com.foodexpress.data.DemoDataLoader;
import com.foodexpress.data.DemoDataResetter;
import com.foodexpress.data.DemoDataStore;
import com.foodexpress.repository.CouponRepository;
import com.foodexpress.repository.MenuItemRepository;
import com.foodexpress.repository.NotificationRepository;
import com.foodexpress.repository.OrderRepository;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.repository.ReviewRepository;
import com.foodexpress.repository.RiderRepository;
import com.foodexpress.repository.UserRepository;
import com.foodexpress.repository.inmemory.InMemoryCouponRepository;
import com.foodexpress.repository.inmemory.InMemoryMenuItemRepository;
import com.foodexpress.repository.inmemory.InMemoryNotificationRepository;
import com.foodexpress.repository.inmemory.InMemoryOrderRepository;
import com.foodexpress.repository.inmemory.InMemoryRestaurantRepository;
import com.foodexpress.repository.inmemory.InMemoryReviewRepository;
import com.foodexpress.repository.inmemory.InMemoryRiderRepository;
import com.foodexpress.repository.inmemory.InMemoryUserRepository;
import com.foodexpress.util.IdGenerator;

/**
 * Builds a complete, isolated object graph for a test.
 *
 * <p>Every test gets its own {@link DemoDataStore}, so tests never see each other's data and
 * can run in any order. This mirrors what {@code AppConfig} does at runtime, minus JavaFX.</p>
 */
public final class TestFixture {

    public final DemoDataStore store = new DemoDataStore();
    public final IdGenerator ids = new IdGenerator();

    public final UserRepository users = new InMemoryUserRepository(store);
    public final RestaurantRepository restaurants = new InMemoryRestaurantRepository(store);
    public final MenuItemRepository menus = new InMemoryMenuItemRepository(store);
    public final OrderRepository orders = new InMemoryOrderRepository(store);
    public final RiderRepository riders = new InMemoryRiderRepository(store);
    public final CouponRepository coupons = new InMemoryCouponRepository(store);
    public final ReviewRepository reviews = new InMemoryReviewRepository(store);
    public final NotificationRepository notifications = new InMemoryNotificationRepository(store);

    public final DemoDataLoader loader = new DemoDataLoader(ids, users, restaurants, menus,
            orders, riders, coupons, reviews, notifications, store);
    public final DemoDataResetter resetter = new DemoDataResetter(store, loader, ids);

    /** Creates a fixture with the full demo dataset already loaded. */
    public static TestFixture loaded() {
        TestFixture fixture = new TestFixture();
        fixture.resetter.loadInitialData();
        return fixture;
    }

    /** Creates an empty fixture, for tests that want to build their own data. */
    public static TestFixture empty() {
        return new TestFixture();
    }
}
