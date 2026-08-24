# FoodExpress — Architecture

FoodExpress is a **JavaFX desktop demonstration application**. It contains no database,
no network layer and no external backend. Every byte of application state lives in memory
and is discarded when the process exits.

---

## 1. Architectural style

The application follows a classic **MVC + Repository + Service** layering, wired together by
a single composition root.

```
                    ┌──────────────────────────────────────────┐
   FXML + CSS  ───▶ │  Controller  (JavaFX, @FXML, event code) │
                    └───────────────┬──────────────────────────┘
                                    │ calls (never bypassed)
                    ┌───────────────▼──────────────────────────┐
                    │  Service  (all business rules, BigDecimal │
                    │  arithmetic, status machine, validation)  │
                    └───────────────┬──────────────────────────┘
                                    │ depends on interfaces only
                    ┌───────────────▼──────────────────────────┐
                    │  Repository interface (repository/)       │
                    └───────────────┬──────────────────────────┘
                                    │ single implementation family
                    ┌───────────────▼──────────────────────────┐
                    │  InMemory*Repository (repository/inmemory)│
                    │  Map<Long,Entity> + ObservableList        │
                    └───────────────┬──────────────────────────┘
                                    │
                    ┌───────────────▼──────────────────────────┐
                    │  DemoDataStore (holds the collections)    │
                    │  filled by DemoDataLoader                 │
                    └──────────────────────────────────────────┘
```

### Why a repository interface at all, with no database?

The interface boundary is what keeps the demo honest: services are written against a
persistence contract, so the fact that the only implementation is a `HashMap` never leaks
into business code. Swapping in a real store later would touch `repository/inmemory/` and
`AppConfig` alone.

---

## 2. Package map

| Package | Responsibility | May depend on |
|---|---|---|
| `com.foodexpress` | `Main` (JavaFX `Application`), `Launcher` (non-modular entry point) | config, util |
| `config` | `AppConfig` composition root: builds every repository and service exactly once | everything below |
| `controller.*` | JavaFX controllers, one per screen; wiring and presentation only | service, dto, model (read-only), util |
| `controller.common` | The shared shell, the content router, and the `UiFactory` / `TableFactory` builders for cards, badges, stat tiles, tables and empty states | service, model, util |
| `model` | Plain Java entities and enums; no framework annotations, no persistence | (nothing) |
| `repository` | Storage contracts | model |
| `repository.inmemory` | `Map<Long, Entity>` and `ObservableList` implementations | model, data |
| `service` | Business rules, validation, money arithmetic, status transitions, notifications | repository, model, dto, exception |
| `session` | `SessionManager` — the currently logged-in user | model |
| `data` | `DemoDataStore`, `DemoDataLoader`, `DemoDataResetter` | model, util |
| `dto` | Immutable value carriers between service and controller | model |
| `validation` | Reusable field validators | exception |
| `exception` | Application exception hierarchy | (nothing) |
| `util` | `IdGenerator`, `MoneyUtil`, `DateTimeUtil`, `Navigator`, `AlertUtil`, `FxmlView` | model |

**Forbidden edges:** controller to repository, controller to `DemoDataStore`,
service to controller, model to anything.

---

## 3. Composition root — `AppConfig`

`AppConfig` is created once by `Main.start()`. It:

1. Creates the `DemoDataStore` and the `IdGenerator`.
2. Creates all eight in-memory repositories over that store.
3. Runs `DemoDataLoader.load()` to fill them.
4. Creates all twelve services with constructor injection.
5. Creates the `SessionManager`.
6. Exposes typed getters used by the `Navigator` when it instantiates controllers.

Because there is exactly one `AppConfig` per run, every dashboard reads and writes the same
collections. That is the mechanism behind "an order placed by the customer appears instantly
in the manager and admin screens".

Controllers are instantiated through a **controller factory** installed on every `FXMLLoader`,
so controllers receive their services through their constructors rather than reaching for a
static singleton.

---

## 4. Data flow — placing an order

```
CheckoutController.onPlaceOrder()
  └─▶ CheckoutService.placeOrder(PlaceOrderRequest)
        ├─ CartService.getCart(customerId)                  read the live cart
        ├─ validate: cart not empty, restaurant open, address chosen
        ├─ CouponService.apply(code, subtotal)              re-validated, never trusted from UI
        ├─ recompute subtotal / discount / delivery / service / total   (BigDecimal only)
        ├─ build Order + OrderItem snapshots (name, unit price copied)
        ├─ OrderRepository.save(order)
        ├─ order.addHistory(PLACED)                          OrderStatusHistory row
        ├─ Payment created (PENDING, or PAID for a successful card simulation)
        ├─ CartService.clear(customerId)
        └─ NotificationService.notify(customer) + notify(restaurant manager)
```

The controller receives an `Order` and navigates to the success screen. It performs no
arithmetic of its own — the spec rule "do not trust totals provided by UI controllers" is
enforced by `CheckoutService` recomputing every figure from the cart.

---

## 5. Order status machine

`OrderService` owns a single static transition table:

```
PLACED            -> ACCEPTED, REJECTED, CANCELLED
ACCEPTED          -> PREPARING, CANCELLED
PREPARING         -> READY_FOR_PICKUP
READY_FOR_PICKUP  -> RIDER_ASSIGNED
RIDER_ASSIGNED    -> PICKED_UP
PICKED_UP         -> ON_THE_WAY
ON_THE_WAY        -> DELIVERED
DELIVERED, REJECTED, CANCELLED -> terminal
```

`OrderService.changeStatus(orderId, target, actorId, note)` is the **only** mutator of
`Order.status`. It:

1. Rejects the call with `BusinessRuleException` if the transition is not in the table.
2. Checks the actor is entitled to make that transition (manager owns the restaurant,
   rider owns the assignment, admin is unrestricted, customer may only cancel).
3. Sets the new status and stamps the relevant timestamp.
4. Appends an `OrderStatusHistory` entry — always, with no exception.
5. Emits notifications for the statuses that matter to the customer, restaurant or rider.

Status jumping is therefore impossible from any screen, because no screen can set the field
directly.

---

## 6. Money

* Every monetary field is `BigDecimal`.
* `MoneyUtil` centralises construction (`MoneyUtil.of("120.00")`), addition, multiplication by
  an item quantity, percentage discounts, and the single rounding policy:
  **2 decimal places, `RoundingMode.HALF_UP`**.
* Totals are recomputed from line items on every read; no total is ever cached in a way that
  could drift.
* `float` and `double` never appear in a monetary context. Ratings, which are not money, are
  the only decimal `double` in the model.

### Fee model

| Component | Rule |
|---|---|
| Subtotal | sum of `unitPrice × quantity` over the cart or order items |
| Discount | from `CouponService`, capped by the coupon's `maxDiscount` |
| Delivery fee | per restaurant; zeroed by a `FREE_DELIVERY` coupon |
| Service fee | 5% of subtotal, capped at BDT 30 |
| Grand total | `subtotal − discount + deliveryFee + serviceFee`, floored at zero |

---

## 7. In-memory storage design

`DemoDataStore` holds one collection per entity type:

```java
Map<Long, User> users;                  ObservableList<User> userList;
Map<Long, Restaurant> restaurants;      ObservableList<Restaurant> restaurantList;
Map<Long, MenuItem> menuItems;          ObservableList<MenuItem> menuItemList;
Map<Long, MenuCategory> menuCategories;
Map<Long, Order> orders;                ObservableList<Order> orderList;
Map<Long, Rider> riders;                ObservableList<Rider> riderList;
Map<Long, DeliveryAssignment> assignments;
Map<Long, Coupon> coupons;              ObservableList<Coupon> couponList;
Map<Long, Review> reviews;              ObservableList<Review> reviewList;
Map<Long, Notification> notifications;  ObservableList<Notification> notificationList;
Map<Long, Complaint> complaints;        ObservableList<Complaint> complaintList;
```

Rules:

* The `Map` is the authority for identity lookup; the `ObservableList` is the UI-facing mirror.
  Repository `save`/`delete` keep the two in step in a single method so they cannot diverge.
* `findAll()` returns `List.copyOf(...)` or `Collections.unmodifiableList(...)`;
  a caller can never mutate storage by accident.
* `observableXxx()` returns `FXCollections.unmodifiableObservableList(...)` so screens can bind
  and observe but not write.
* IDs come from `IdGenerator`, one `AtomicLong` sequence per entity type, so IDs are unique and
  stable within a run.

### Reset

`DemoDataResetter.reset()` clears every collection, resets every `AtomicLong` sequence to its
starting value, and re-runs `DemoDataLoader.load()`. Because the `ObservableList` instances are
cleared and refilled rather than replaced, screens already bound to them refresh automatically.
The admin "Reset Demo Data" action calls exactly this, behind a confirmation dialog.

---

## 8. Session and navigation

* `SessionManager` holds the current `User` as an observable property, and exposes typed
  accessors — `requireCustomer()`, `requireManager()`, `requireRider()`, `requireAdmin()` —
  each of which fails loudly if the wrong role reaches a screen. Signing out clears it.
* `Navigator` owns the primary `Stage`. It loads an FXML, applies the stylesheets, installs
  the controller factory, and swaps the scene root. `openDialog(view, title, initializer)`
  opens a modal screen, configuring its controller before it becomes visible; that is how the
  menu-item editor, coupon editor and review dialog receive what they are editing.
* `ContentRouter` swaps the screen shown *inside* the dashboard shell, and keeps a small back
  stack so a details screen can return to the list that opened it. A screen such as the
  restaurant list can therefore open the restaurant details without knowing anything about the
  shell it lives in.

### One shell, four roles

There is a single `AppShell.fxml`: a `BorderPane` with a reusable sidebar on the left, a top
bar, and a content area. `AppShellController` reads the signed-in user's role and builds the
sidebar from a list of `NavItem` records:

| Role | Sidebar |
|---|---|
| `CUSTOMER` | Browse · Cart · Orders · Favourites · Notifications · Profile |
| `RESTAURANT_MANAGER` | Dashboard · Orders · Menu · Sales · Reviews · Profile |
| `RIDER` | Dashboard · History · Earnings |
| `ADMIN` | Dashboard · Assign riders · Orders · Users · Restaurants · Riders · Coupons · Complaints · Analytics |

Adding a screen is a one-line change to that list rather than a new shell, which is what the
specification's "reusable sidebar" requirement is really asking for. `FxmlView.dashboardFor()`
gives the landing screen for a role, and the shell opens it first.

---

## 9. Threading

The application is effectively synchronous — in-memory operations complete in microseconds.
JavaFX `Task` is used **only** where the spec asks for a simulated long-running operation:

* the splash screen's startup delay,
* the simulated payment authorisation on checkout.

Everything else runs on the FX Application Thread, and no operation blocks it for a
perceptible time. `Task` results are applied through `setOnSucceeded`, never by blocking
`get()`.

---

## 10. Error handling

```
AppException (RuntimeException)
 ├── ValidationException      bad user input; field-level messages
 ├── AuthException            unknown email, wrong password, blocked account
 ├── BusinessRuleException    illegal status transition, cross-restaurant cart, ineligible review
 └── NotFoundException        id not present in a repository
```

Controllers catch `AppException` and render it through `AlertUtil` as a friendly dialog;
anything else is logged at ERROR by SLF4J/Logback and shown as a generic failure message.
An uncaught-exception handler is installed on the FX thread so no failure disappears silently.

---

## 11. Security note

Passwords are hashed with **BCrypt** (`org.mindrot:jbcrypt`) even though nothing is persisted,
so the demo shows the correct pattern: the plain password is never stored on the `User`, and
login compares with `BCrypt.checkpw`. Payment is a pure simulation — no card number is ever
requested, entered or stored.

---

## 12. Testing strategy

JUnit 5. Each test builds a fresh object graph over a fresh `DemoDataStore` — `TestFixture` for
the repositories, `ServiceFixture` for the full service layer — so tests are completely
isolated and can run in any order.

Because the whole application is in-memory, a "unit" test and an "integration" test cost the
same, so the tests exercise the real services rather than stand-ins. What a test proves is
therefore what the application actually does.

`FxmlLoadTest` additionally starts a real JavaFX toolkit and loads **every** screen in the
`FxmlView` registry through the real controller factory, with an appropriate user signed in. A
broken screen fails the build rather than surfacing during a demonstration.

Coverage targets every rule the specification lists, plus the complete end-to-end flow in
`DemoFlowTest`. The exact results and the notable cases are in
[testing.md](testing.md).
