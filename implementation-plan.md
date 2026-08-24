# FoodExpress — Implementation Plan

**Project:** FoodExpress — a Foodpanda-inspired desktop food-ordering and delivery
demonstration application.
**Nature:** Frontend + application-logic demonstration. **No database of any kind.**
All state lives in memory for the duration of a single application run.

---

## 0. Repository state at Phase 0

The working directory `e:\4-1\JavaFX project` was **empty** (no source, no `pom.xml`,
not a git repository). Everything is created from scratch by this plan.

### Toolchain provisioned

The machine had **JDK 17 only** and **no Maven**. Because the specification requires
Java 21 and Maven, both were installed locally (user-scope, no administrator rights):

| Tool | Version | Location |
|---|---|---|
| JDK | Temurin 21.0.12.1+1 | `C:\Users\ASUS\tools\jdk-21.0.12.1+1` |
| Maven | Apache Maven 3.9.9 | `C:\Users\ASUS\tools\apache-maven-3.9.9` |

The pre-existing `C:\Program Files\Eclipse Adoptium\jdk-17.0.17.10-hotspot` was left
untouched. Helper scripts (`build.cmd`, `test.cmd`, `run.cmd`) are added in Phase 1 so the
correct JDK/Maven are used without changing global `PATH` / `JAVA_HOME`.

---

## 1. Hard constraints (non-negotiable)

* No PostgreSQL, MySQL, SQLite, JDBC, Hibernate, JPA, Spring, REST API, or external backend.
* No `DatabaseConnection`, no DAO classes, no `.sql` files, no database dependency in `pom.xml`.
* No Lombok. No Java preview features.
* All money is `BigDecimal`. `float` / `double` are never used for money.
* All timestamps are `LocalDateTime`.
* Controllers hold no business logic and own no global collections.
* Repository interfaces are the only thing services talk to; only
  `repository.inmemory.*` implementations hold data.
* `DemoDataLoader` is the single source of the initial dataset.
* All dashboards share the same repository instances, so a change made in one role's screen
  is visible immediately in another role's screen within the same run.

---

## 2. Phase breakdown

| Phase | Title | Deliverable | Exit criteria |
|---|---|---|---|
| 0 | Planning | `implementation-plan.md`, `docs/architecture.md`, `.gitignore` | Plan written; no application code |
| 1 | Project setup | `pom.xml`, `Main`, `Launcher`, `AppConfig`, splash + login FXML, CSS, `Navigator`, `AlertUtil`, exception types | `mvn clean compile` and `mvn test` green |
| 2 | Model and demo data | Enums, model classes, 8 repository interfaces plus 8 in-memory implementations, `IdGenerator`, `DemoDataStore`, `DemoDataLoader`, `DemoDataResetter` | Demo-data count tests green |
| 3 | Authentication | `AuthService`, `SessionManager`, BCrypt verification, registration, role routing, logout, demo-accounts panel | Login and registration tests green; app launches |
| 4 | Customer browsing | Customer home, search, category and open filters, sorting, restaurant details, menu cards, favourites | All data sourced from services |
| 5 | Cart and checkout | `CartService`, `CouponService`, `CheckoutService`, cart screen, checkout screen, order success | Money arithmetic tests green |
| 6 | Restaurant dashboard | Profile, open/close, menu CRUD, incoming orders, accept/reject, PREPARING, READY_FOR_PICKUP, sales, reviews | Ownership tests green |
| 7 | Admin and rider assignment | Users, restaurants, riders, order monitor, coupons, complaints, analytics, rider assignment, reset demo data | Assignment tests green |
| 8 | Rider delivery | Online toggle, accept assignment, PICKED_UP to ON_THE_WAY to DELIVERED, history, earnings | Delivery tests green |
| 9 | Tracking and review | Active-order timeline, ETA, history, details, cancellation, restaurant and rider reviews, notifications | Review-eligibility tests green |
| 10 | Polish, testing, audit | UI polish, full test suite, end-to-end demo verification, README and all docs | `mvn clean test` and `mvn clean package` green; demo flow verified |

Each phase follows: inspect, state files, implement, `mvn clean compile`, run tests, fix,
summarise, stop.

---

## 3. Complete project tree

```
JavaFX project/
├── pom.xml
├── README.md
├── implementation-plan.md
├── .gitignore
├── build.cmd / test.cmd / run.cmd
├── docs/
│   ├── architecture.md
│   ├── requirements.md
│   ├── use-cases.md
│   ├── testing.md
│   ├── demo-script.md
│   ├── limitations.md
│   └── future-work.md
├── src/main/java/com/foodexpress/
│   ├── Main.java
│   ├── Launcher.java
│   ├── config/AppConfig.java
│   ├── controller/
│   │   ├── auth/        SplashController, LoginController, RegisterController, DemoAccountsController
│   │   ├── customer/    CustomerShellController, HomeController, RestaurantSearchController,
│   │   │                RestaurantDetailsController, CartController, CheckoutController,
│   │   │                OrderSuccessController, OrderTrackingController, OrderHistoryController,
│   │   │                OrderDetailsController, AddressesController, FavouritesController,
│   │   │                CustomerProfileController, NotificationsController, ReviewDialogController
│   │   ├── restaurant/  RestaurantShellController, RestaurantDashboardController,
│   │   │                RestaurantProfileController, MenuManagementController,
│   │   │                MenuItemDialogController, IncomingOrdersController,
│   │   │                RestaurantOrderDetailsController, RestaurantOrderHistoryController,
│   │   │                SalesAnalyticsController, RestaurantReviewsController
│   │   ├── rider/       RiderShellController, RiderDashboardController, AssignedDeliveryController,
│   │   │                ActiveDeliveryController, DeliveryHistoryController, EarningsController,
│   │   │                RiderProfileController
│   │   ├── admin/       AdminShellController, AdminDashboardController, UserManagementController,
│   │   │                RestaurantManagementController, RiderManagementController,
│   │   │                OrderMonitoringController, RiderAssignmentController,
│   │   │                CouponManagementController, ComplaintsController, AdminAnalyticsController
│   │   └── common/      SidebarController, TopBarController, UiFactory
│   ├── model/
│   │   ├── enums/  Role, UserStatus, RestaurantApprovalStatus, OrderStatus, PaymentMethod,
│   │   │           PaymentStatus, RiderApprovalStatus, CouponType, NotificationType,
│   │   │           ComplaintStatus, ReviewTarget
│   │   ├── User, Customer, RestaurantManager, Rider, Restaurant, MenuCategory, MenuItem,
│   │   ├── Address, Cart, CartItem, Coupon, Order, OrderItem, Payment,
│   │   └── DeliveryAssignment, Review, Notification, Complaint, OrderStatusHistory
│   ├── repository/
│   │   ├── UserRepository, RestaurantRepository, MenuItemRepository, OrderRepository,
│   │   ├── RiderRepository, CouponRepository, ReviewRepository, NotificationRepository
│   │   └── inmemory/  InMemoryUserRepository ... InMemoryNotificationRepository (8 classes)
│   ├── service/
│   │   ├── AuthService, RestaurantService, MenuService, CartService, CheckoutService,
│   │   ├── OrderService, RiderService, AdminService, CouponService, ReviewService,
│   │   └── NotificationService, AnalyticsService
│   ├── session/SessionManager.java
│   ├── data/  DemoDataStore, DemoDataLoader, DemoDataResetter
│   ├── dto/   CartTotals, CouponApplication, PlaceOrderRequest, RegistrationRequest,
│   │          SalesSummary, RiderEarnings, AdminDashboardStats, RestaurantDashboardStats
│   ├── validation/  Validators, ValidationResult
│   ├── exception/   AppException, ValidationException, AuthException,
│   │                BusinessRuleException, NotFoundException
│   └── util/  IdGenerator, MoneyUtil, DateTimeUtil, Navigator, AlertUtil, FxmlView
├── src/main/resources/com/foodexpress/
│   ├── fxml/{auth,customer,restaurant,rider,admin,common}/*.fxml
│   ├── css/{app.css, components.css}
│   ├── images/
│   └── icons/
├── src/main/resources/logback.xml
└── src/test/java/com/foodexpress/
    ├── service/     AuthServiceTest, CartServiceTest, CouponServiceTest, CheckoutServiceTest,
    │                OrderServiceTest, RiderServiceTest, AdminServiceTest, ReviewServiceTest,
    │                AnalyticsServiceTest, MenuServiceTest, RestaurantServiceTest
    ├── repository/  InMemoryRepositoryTest, DemoDataLoaderTest, DemoDataResetterTest
    └── validation/  ValidatorsTest, MoneyUtilTest
```

---

## 4. Maven dependencies

| Group | Artifact | Version | Scope |
|---|---|---|---|
| org.openjfx | javafx-controls | 21.0.4 | compile |
| org.openjfx | javafx-fxml | 21.0.4 | compile |
| org.mindrot | jbcrypt | 0.4 | compile |
| org.slf4j | slf4j-api | 2.0.13 | compile |
| ch.qos.logback | logback-classic | 1.5.6 | runtime |
| org.junit.jupiter | junit-jupiter | 5.10.2 | test |

Plugins: `maven-compiler-plugin` 3.13.0 (release 21), `maven-surefire-plugin` 3.2.5,
`javafx-maven-plugin` 0.0.8 with `mainClass = com.foodexpress.Main`,
`maven-jar-plugin` with manifest main class `com.foodexpress.Launcher`.

**Explicitly absent:** any JDBC driver, PostgreSQL, HikariCP, Hibernate, JPA, Spring, Lombok.

---

## 5. Model relationships

```
User (id, fullName, email, passwordHash, phone, role, status, createdAt)
 ├── Customer            1 ---- * Address        (customer.addresses)
 │                       1 ---- 0..1 Cart        (one live cart per customer)
 │                       1 ---- * Order
 │                       * ---- * Restaurant     (favouriteRestaurantIds)
 ├── RestaurantManager   1 ---- 1 Restaurant     (restaurantId)
 ├── Rider               1 ---- * DeliveryAssignment
 └── Admin               (User with role ADMIN)

Restaurant 1 ---- * MenuCategory 1 ---- * MenuItem
Restaurant 1 ---- * Order
Restaurant 1 ---- * Review (restaurant reviews)

Cart 1 ---- * CartItem ---- 1 MenuItem (live reference; price read when added)
Cart   ---- 0..1 Restaurant (single-restaurant rule)
Cart   ---- 0..1 Coupon (applied coupon code)

Order 1 ---- * OrderItem            (immutable name and price snapshots)
Order 1 ---- 1 Payment
Order 1 ---- * OrderStatusHistory   (append-only)
Order 0..1 -- 1 DeliveryAssignment -- 1 Rider
Order 0..1 -- 1 Coupon (applied)
Order 1 ---- 1 delivery address snapshot
Order 0..2 -- Review (at most one RESTAURANT review and one RIDER review)

Complaint    ---- 1 Order, 1 User (raiser)
Notification ---- 1 User (recipient), optional orderId
```

### Key invariants

1. A `Cart` may reference at most one `restaurantId`; adding an item from a different
   restaurant requires an explicit clear.
2. `CartItem.quantity >= 1`.
3. An unavailable `MenuItem`, or an item belonging to a closed or unapproved restaurant,
   cannot be added.
4. `OrderItem` stores `itemName` and `unitPrice` copied at placement time; later menu edits
   never change historical orders.
5. Every `Order.status` mutation appends exactly one `OrderStatusHistory` row.
6. `Payment.status` for `CASH_ON_DELIVERY` becomes `PAID` only when the order reaches `DELIVERED`.
7. A `Review` requires `Order.status == DELIVERED` and `review.customerId == order.customerId`.

### Order status machine (the only legal transitions)

```
PLACED            -> ACCEPTED | REJECTED | CANCELLED
ACCEPTED          -> PREPARING | CANCELLED
PREPARING         -> READY_FOR_PICKUP
READY_FOR_PICKUP  -> RIDER_ASSIGNED
RIDER_ASSIGNED    -> PICKED_UP
PICKED_UP         -> ON_THE_WAY
ON_THE_WAY        -> DELIVERED
REJECTED / CANCELLED / DELIVERED -> (terminal)
```

Any other transition throws `BusinessRuleException`. Status jumping is impossible by construction.

---

## 6. Repository interfaces

All repositories return unmodifiable views or fresh copies; internal collections are never
handed out directly.

```java
public interface CrudRepository<T> {
    T save(T entity);              // insert or replace by id
    Optional<T> findById(long id);
    List<T> findAll();             // unmodifiable snapshot
    boolean deleteById(long id);
    long count();
    void clear();
}
```

| Interface | Additional methods |
|---|---|
| `UserRepository` | `findByEmail`, `existsByEmail`, `findByRole`, `observableUsers` |
| `RestaurantRepository` | `findByManagerId`, `findByCategory`, `search`, `findApproved`, `observableRestaurants` |
| `MenuItemRepository` | `findByRestaurantId`, `findByCategoryId`, `findAvailableByRestaurantId`, `saveCategory`, `findCategoriesByRestaurantId`, `deleteCategory`, `observableItems` |
| `OrderRepository` | `findByCustomerId`, `findByRestaurantId`, `findByRiderId`, `findByStatus`, `findActiveByCustomerId`, `findByOrderNumber`, `observableOrders` |
| `RiderRepository` | `findByUserId`, `findOnlineApproved`, `saveAssignment`, `findAssignmentsByRiderId`, `findAssignmentByOrderId`, `observableRiders` |
| `CouponRepository` | `findByCode`, `findActive`, `observableCoupons` |
| `ReviewRepository` | `findByRestaurantId`, `findByRiderId`, `findByOrderId`, `existsForOrderAndTarget`, `observableReviews` |
| `NotificationRepository` | `findByUserId`, `findUnreadByUserId`, `markRead`, `markAllRead`, `observableNotifications` |

Complaints are a small admin-only collection held by `DemoDataStore` and exposed through
`AdminService`; the specification does not list a dedicated complaint repository interface.

---

## 7. Layering rules

```
FXML  ->  Controller  ->  Service  ->  Repository interface
                                            └-> InMemory*Repository  ->  DemoDataStore
```

* A controller may reference services and DTOs only.
* A service may reference repository interfaces, models, DTOs and other services.
* A repository implementation may reference models and `DemoDataStore` only.
* `AppConfig` is the composition root: it constructs exactly one instance of every repository
  and service and hands them out. Constructor injection is used everywhere practical.

---

## 8. Acceptance criteria per role

### CUSTOMER
1. Logs in with `customer@foodexpress.com` / `customer123` and lands on the customer dashboard.
2. Sees at least 3 restaurants as cards with rating, delivery fee, ETA and open/closed badge.
3. Can search by name or cuisine, filter by category, filter open-only, sort by rating and by delivery fee.
4. Opens a restaurant and sees its menu grouped into 3 to 5 categories with at least 8 items.
5. Adding an item from a second restaurant raises a confirm-and-clear dialog.
6. Cannot add an unavailable item; quantity can never drop below 1.
7. `WELCOME20`, `SAVE100` and `FREEDEL` each change the total exactly as specified;
   `SAVE100` is rejected below BDT 500.
8. Places an order: order number generated, cart cleared, order appears in history and in the
   restaurant dashboard immediately.
9. Tracks the active order on a visual timeline with an estimated delivery time.
10. Cancels an order only while it is `PLACED` or `ACCEPTED`.
11. Reviews only a `DELIVERED` order, once for the restaurant and once for the rider.
12. Sees notifications, edits the profile, and picks among at least 4 addresses.

### RESTAURANT_MANAGER
1. Logs in with `manager@foodexpress.com` / `manager123` and sees only their own restaurant.
2. Toggles open/closed and the customer view reflects it immediately.
3. Adds, edits, removes menu items and toggles availability; changes reach customers at once.
4. Sees incoming `PLACED` orders and can accept or reject; rejection requires confirmation.
5. Moves `ACCEPTED -> PREPARING -> READY_FOR_PICKUP`; no other transition is offered.
6. Sees a sales summary (order count, gross revenue, average order value, top items) and reviews.
7. Cannot open, mutate or even see another restaurant's data.

### RIDER
1. Logs in with `rider@foodexpress.com` / `rider123`.
2. Toggles online and offline; only online and approved riders are assignable.
3. Sees the delivery assigned to them, accepts it, then marks `PICKED_UP -> ON_THE_WAY -> DELIVERED`.
4. On delivery: delivered timestamp set, earnings incremented, cash-on-delivery payment set to
   `PAID`, history row appended, customer and restaurant notified.
5. Sees delivery history and total earnings.
6. Any attempt to act on another rider's order is rejected.

### ADMIN
1. Logs in with `admin@foodexpress.com` / `admin123`.
2. Dashboard shows live counts: users, restaurants, riders, orders by status, revenue.
3. Blocks and unblocks a user; a blocked user can no longer log in.
4. Approves and rejects restaurants; approves and suspends riders.
5. Monitors every order with filters by status and restaurant.
6. Assigns an online rider to a `READY_FOR_PICKUP` order, which creates a `DeliveryAssignment`,
   sets the order rider, moves the status to `RIDER_ASSIGNED`, appends history and notifies the
   rider and the customer.
7. Creates, edits and deactivates coupons; a deactivated coupon stops applying at checkout.
8. Views complaints and analytics.
9. "Reset Demo Data" restores the exact initial dataset after a confirmation dialog.

### CROSS-ROLE
1. An order placed by the customer is visible in the manager, admin and (once assigned) rider
   screens within the same run, without a restart.
2. Closing the application discards every change; the next start shows the original demo data.
