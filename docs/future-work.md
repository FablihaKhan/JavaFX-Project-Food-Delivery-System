# FoodExpress — Future Work

What a production version would need, in the order it would sensibly be tackled. Each item
notes what already exists, so the size of the step is clear.

---

## 1. Persistence

**The step:** replace the in-memory repositories with a real database.

**What already helps:** services depend on the eight repository *interfaces*, never on the
in-memory classes. A JPA or JDBC implementation would live beside `repository/inmemory/` and be
selected in `AppConfig`. No service, controller or FXML file would change.

**What else it needs**
- Schema and migrations (Flyway or Liquibase)
- Transaction boundaries around the multi-step operations — placing an order writes an order,
  items, history and a payment, and clears a cart, which must succeed or fail together
- Optimistic locking on `Order`, so two dashboards cannot change one order's status at once
- Replacing the `AtomicLong` id sequences with database-generated keys

---

## 2. From one desktop application to a real system

**The step:** split the current single process into a server and clients.

The service layer is already the natural API surface: each service method maps closely to an
endpoint. The realistic shape is a backend exposing those services, with the JavaFX application
becoming one client alongside a customer mobile app and a rider mobile app.

**What it needs**
- Authentication tokens rather than an in-process `SessionManager`
- Server-side authorisation, since a client can no longer be trusted with the ownership checks
  that `RestaurantService`, `RiderService` and `OrderService` perform today
- Push updates, so a manager's order queue and a customer's tracking screen change without a
  refresh
- API versioning

---

## 3. Real payments

- Integrate a gateway (bKash, Nagad, SSLCommerz or Stripe) with hosted payment pages, so card
  data never reaches the application
- Webhooks for asynchronous settlement, replacing the immediate simulated result
- Refunds for cancelled and rejected orders, and reconciliation for cash on delivery
- PCI-DSS considerations, logging and audit

The `Payment` model and `PaymentStatus` enum already carry the states a real integration needs.

---

## 4. Live delivery tracking

- Rider location from the mobile app, with a map on the customer's tracking screen
- Estimates from real distance and traffic rather than a fixed per-restaurant figure
- Automatic dispatch by proximity and workload, replacing manual assignment
- Route guidance for the rider

---

## 5. Notifications that leave the application

- Push notifications to the customer and rider apps
- Email for receipts and account events
- SMS for delivery updates
- Per-user notification preferences

`NotificationService` is already the single place notifications are created, so the change is
to its delivery mechanism rather than to its callers.

---

## 6. Search and performance

- Full-text search over restaurants and dishes, with typo tolerance
- Indexed and paginated queries in place of the current linear scans
- Caching for the browse screen, which is the most-hit view
- Lazy loading of long lists

---

## 7. Richer product features

**Customer**
- Scheduled orders and repeat ordering
- Multiple carts, one per restaurant
- Dietary filters and allergen information
- Loyalty points and referrals
- In-app support chat

**Restaurant**
- Opening hours per day rather than a single open/closed switch
- Item options and add-ons — size, extras, spice level
- Stock counts, so an item sells out automatically
- Promotions run by the restaurant itself
- Printable kitchen tickets

**Rider**
- Shift scheduling and availability windows
- Batched deliveries
- Weekly earnings statements and payouts

**Admin**
- Role-based permissions within the admin role
- An audit log of every administrative action
- Commission and settlement reporting
- Fraud signals

---

## 8. Quality and operations

- Click-driven UI tests with TestFX, on top of the current service and screen-loading tests
- Continuous integration running `mvn clean verify` on every push
- Test coverage reporting
- Static analysis: SpotBugs, Error Prone, Checkstyle
- Structured logging with correlation ids
- Health checks and metrics, once there is a server to monitor

---

## 9. Accessibility and internationalisation

- Screen-reader labels on every interactive control
- Full keyboard navigation with a visible focus order
- A high-contrast theme, and respect for the system's larger-text setting
- Bangla and English, with the currency and date formats following the locale
- Right-to-left support, if the platform expands

---

## 10. Packaging and distribution

- A self-contained installer with `jpackage`, so no JDK is needed to run it
- Code signing
- Automatic updates
- A crash reporter

---

## Roughly, in what order

| Priority | Work | Why first |
|---|---|---|
| 1 | Persistence | Everything else assumes data survives |
| 2 | Server split and authorisation | Needed before any real user touches it |
| 3 | Real payments | The point at which it can take money |
| 4 | Push notifications | Expected by users the moment it is real |
| 5 | Live tracking and dispatch | The main competitive feature |
| 6 | Search, performance, richer features | Once the foundation holds |
| 7 | Accessibility and internationalisation | Required for a Bangladeshi launch |
| 8 | Packaging | When there is something worth distributing |
