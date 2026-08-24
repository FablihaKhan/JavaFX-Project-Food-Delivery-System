package com.foodexpress.config;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.foodexpress.controller.common.ContentRouter;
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
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.Navigator;

import javafx.stage.Stage;
import javafx.util.Callback;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Composition root of the application.
 *
 * <p>Exactly one {@code AppConfig} exists per run. It builds the demo data store, the id
 * generator, one instance of every repository and every service, and hands them to controllers
 * through a JavaFX controller factory. Sharing one set of repositories is what makes an order
 * placed on the customer screen appear immediately on the manager, admin and rider screens.</p>
 *
 * <p>Wiring is done by a deliberately small reflective resolver rather than a framework: a
 * controller declares what it needs as constructor parameters, and the factory supplies the
 * registered instance for each parameter type.</p>
 */
public final class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    /** Registered singletons, keyed by the type a controller can ask for. */
    private final Map<Class<?>, Object> components = new LinkedHashMap<>();

    private final Navigator navigator;
    private final DemoDataStore store;
    private final IdGenerator idGenerator;
    private final DemoDataResetter demoDataResetter;

    public AppConfig(Stage primaryStage) {
        this.navigator = new Navigator(primaryStage);
        register(Navigator.class, navigator);

        // --- data layer -------------------------------------------------------
        this.store = new DemoDataStore();
        this.idGenerator = new IdGenerator();
        register(DemoDataStore.class, store);
        register(IdGenerator.class, idGenerator);

        UserRepository userRepository = new InMemoryUserRepository(store);
        RestaurantRepository restaurantRepository = new InMemoryRestaurantRepository(store);
        MenuItemRepository menuItemRepository = new InMemoryMenuItemRepository(store);
        OrderRepository orderRepository = new InMemoryOrderRepository(store);
        RiderRepository riderRepository = new InMemoryRiderRepository(store);
        CouponRepository couponRepository = new InMemoryCouponRepository(store);
        ReviewRepository reviewRepository = new InMemoryReviewRepository(store);
        NotificationRepository notificationRepository = new InMemoryNotificationRepository(store);

        register(UserRepository.class, userRepository);
        register(RestaurantRepository.class, restaurantRepository);
        register(MenuItemRepository.class, menuItemRepository);
        register(OrderRepository.class, orderRepository);
        register(RiderRepository.class, riderRepository);
        register(CouponRepository.class, couponRepository);
        register(ReviewRepository.class, reviewRepository);
        register(NotificationRepository.class, notificationRepository);

        // --- demo data --------------------------------------------------------
        DemoDataLoader loader = new DemoDataLoader(idGenerator, userRepository,
                restaurantRepository, menuItemRepository, orderRepository, riderRepository,
                couponRepository, reviewRepository, notificationRepository, store);
        this.demoDataResetter = new DemoDataResetter(store, loader, idGenerator);
        register(DemoDataLoader.class, loader);
        register(DemoDataResetter.class, demoDataResetter);

        demoDataResetter.loadInitialData();

        // --- session and services --------------------------------------------
        SessionManager sessionManager = new SessionManager();
        register(SessionManager.class, sessionManager);

        register(AuthService.class, new AuthService(userRepository, notificationRepository,
                sessionManager, idGenerator));

        RestaurantService restaurantService =
                new RestaurantService(restaurantRepository, userRepository);
        MenuService menuService =
                new MenuService(menuItemRepository, restaurantRepository, idGenerator);
        CouponService couponService = new CouponService(couponRepository, idGenerator);
        CartService cartService =
                new CartService(restaurantService, menuService, couponService);

        NotificationService notificationService =
                new NotificationService(notificationRepository, restaurantRepository, idGenerator);
        OrderService orderService = new OrderService(orderRepository, restaurantRepository,
                notificationService, idGenerator);
        CheckoutService checkoutService = new CheckoutService(cartService, couponService,
                restaurantService, notificationService, orderRepository, menuItemRepository,
                idGenerator);

        register(RestaurantService.class, restaurantService);
        register(MenuService.class, menuService);
        register(CouponService.class, couponService);
        register(CartService.class, cartService);
        ReviewService reviewService = new ReviewService(reviewRepository, orderRepository,
                restaurantRepository, riderRepository, notificationService, idGenerator);
        AnalyticsService analyticsService = new AnalyticsService(orderRepository,
                restaurantRepository, userRepository, riderRepository, reviewRepository, store);

        register(NotificationService.class, notificationService);
        register(OrderService.class, orderService);
        register(CheckoutService.class, checkoutService);
        RiderService riderService =
                new RiderService(riderRepository, orderRepository, orderService, idGenerator);
        AdminService adminService = new AdminService(userRepository, restaurantRepository,
                riderRepository, orderService, riderService, notificationService, store,
                demoDataResetter, cartService, idGenerator);

        register(ReviewService.class, reviewService);
        register(AnalyticsService.class, analyticsService);
        register(RiderService.class, riderService);
        register(AdminService.class, adminService);

        // --- UI navigation ----------------------------------------------------
        register(ContentRouter.class, new ContentRouter(navigator));

        this.navigator.setControllerFactory(controllerFactory());
        log.info("Application context created");
    }

    /** Registers a collaborator so controllers can receive it by constructor parameter type. */
    public <T> void register(Class<T> type, T instance) {
        components.put(type, instance);
    }

    /** Looks a collaborator up; used by tests and by screens that build children by hand. */
    @SuppressWarnings("unchecked")
    public <T> T get(Class<T> type) {
        Object instance = components.get(type);
        if (instance == null) {
            throw new IllegalStateException("No component registered for " + type.getName());
        }
        return (T) instance;
    }

    public Navigator getNavigator() {
        return navigator;
    }

    public DemoDataStore getStore() {
        return store;
    }

    public IdGenerator getIdGenerator() {
        return idGenerator;
    }

    public DemoDataResetter getDemoDataResetter() {
        return demoDataResetter;
    }

    /**
     * Builds the factory handed to every {@code FXMLLoader}. For a controller class it picks
     * the constructor whose parameters can all be satisfied from the registry, preferring the
     * one with the most parameters, and falls back to the no-argument constructor.
     */
    public Callback<Class<?>, Object> controllerFactory() {
        return this::createController;
    }

    private Object createController(Class<?> type) {
        Constructor<?> best = null;
        for (Constructor<?> candidate : type.getConstructors()) {
            if (!canSatisfy(candidate)) {
                continue;
            }
            if (best == null || candidate.getParameterCount() > best.getParameterCount()) {
                best = candidate;
            }
        }
        if (best == null) {
            throw new IllegalStateException("No constructor of " + type.getName()
                    + " can be satisfied by the application context");
        }

        Object[] arguments = new Object[best.getParameterCount()];
        Class<?>[] parameterTypes = best.getParameterTypes();
        for (int i = 0; i < parameterTypes.length; i++) {
            arguments[i] = components.get(parameterTypes[i]);
        }
        try {
            return best.newInstance(arguments);
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("Could not create controller " + type.getName(), e);
        }
    }

    private boolean canSatisfy(Constructor<?> constructor) {
        for (Class<?> parameterType : constructor.getParameterTypes()) {
            if (!components.containsKey(parameterType)) {
                return false;
            }
        }
        return true;
    }
}
