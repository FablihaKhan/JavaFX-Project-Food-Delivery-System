# FoodExpress

A Foodpanda-inspired **desktop food-ordering and delivery demonstration application**, built
with Java 21 and JavaFX 21.

FoodExpress covers the whole journey — a customer browses restaurants and places an order, the
restaurant accepts and cooks it, an administrator assigns a rider, the rider delivers it, and
the customer tracks and reviews it — across four role-specific dashboards in one application.

> **This is a demonstration project.** There is no database, no JDBC, no server and no real
> payment gateway. All data lives in memory for the duration of a single run and is discarded
> when the application closes.

---

## Contents

- [Features](#features)
- [Technology](#technology)
- [Architecture](#architecture)
- [Project structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Build and run](#build-and-run)
- [Demo login credentials](#demo-login-credentials)
- [Testing](#testing)
- [How the demo data works](#how-the-demo-data-works)
- [Known limitations](#known-limitations)
- [Documentation](#documentation)

---

## Features

### Customer
- Sign in, and register a new account during the session
- Browse restaurants as cards, with search, cuisine filter, open-only filter, and sorting by
  recommendation, rating, delivery fee, delivery time or name
- Open a restaurant, browse its menu grouped into categories, jump between sections
- Add food to a cart, change quantities, add per-item notes, remove items
- A cart holds food from one restaurant only; adding from another asks whether to start over
- Apply a demo coupon and see the discount, delivery fee, service fee and total recalculate
- Choose a saved delivery address and a simulated payment method
- Place an order, with a simulated payment (including a deliberate failure option)
- Track an active order on a visual timeline with an estimated delivery time
- View order history and full order details
- Cancel an order while it is still eligible
- Review a delivered order: once for the restaurant, once for the rider
- Favourite restaurants, read notifications, edit the profile, manage addresses

### Restaurant manager
- Dashboard with live figures, orders needing attention, best sellers and latest reviews
- View and edit the restaurant profile: name, description, cuisine, area, fees, timings
- Open or close the restaurant, which customers see immediately
- Manage menu categories, and add, edit or remove menu items
- Mark items available or sold out
- See incoming orders, accept or reject them (rejection asks for a reason)
- Move an order to `PREPARING`, then `READY_FOR_PICKUP`
- Sales analytics: revenue, average order value, discounts given, completion rate, best sellers
- Read customer reviews with a rating distribution

### Rider
- Go online or offline
- See the assigned delivery with pickup, drop-off, items and what to collect
- Accept the assignment, then mark `PICKED_UP`, `ON_THE_WAY` and `DELIVERED`
- Delivery history and demo earnings with per-delivery breakdown

### Administrator
- Platform dashboard: users, restaurants, riders, orders by status, revenue, and a
  "waiting on you" list
- User management with blocking and unblocking
- Restaurant management with approval and rejection
- Rider management with approval and suspension
- Order monitoring across the whole platform, filterable by status and restaurant
- Assign an online rider to an order that is ready for pickup
- Coupon management: create, edit, activate and deactivate
- Complaints handling
- Platform analytics: revenue per restaurant, order outcomes, rider performance
- **Reset demo data** back to the original dataset

---

## Technology

| Area | Choice |
|---|---|
| Language | Java 21 |
| UI | JavaFX 21 with FXML and CSS |
| Build | Maven |
| Collections | `List`, `Map`, `Set`, JavaFX `ObservableList` |
| Persistence | **None** — in-memory repositories only |
| Passwords | BCrypt (`org.mindrot:jbcrypt`) |
| Logging | SLF4J with Logback |
| Testing | JUnit 5 |

**Deliberately not used:** PostgreSQL, MySQL, SQLite, JDBC, Hibernate, JPA, Spring, REST APIs,
any external backend, a real payment gateway, real GPS or maps, Lombok, and Java preview
features.

---

## Architecture

FoodExpress follows **MVC with a service layer and the repository pattern**.

```
FXML + CSS  ──▶  Controller  ──▶  Service  ──▶  Repository interface
                                                      │
                                                      ▼
                                          InMemory*Repository ──▶ DemoDataStore
```

The rules that make this hold together:

- Controllers contain **no business logic** and own **no global collections**. They read from
  services, render what they are given, and pass user actions back.
- Services own every business rule: money arithmetic, the order status machine, coupon
  validation, ownership checks and review eligibility.
- Services depend only on **repository interfaces**, never on the in-memory implementations.
- `AppConfig` is the composition root. It builds one instance of every repository and service
  per run and injects them into controllers through a JavaFX controller factory.
- Because there is exactly one set of repositories, **a change in one dashboard is visible in
  the others immediately** — an order placed by a customer appears in the restaurant, admin and
  rider screens without a restart.

### Money

Every monetary value is a `BigDecimal` scaled to two decimal places with `HALF_UP` rounding,
centralised in `MoneyUtil`. `float` and `double` are never used for money. Totals are
recomputed by `CartService` and again by `CheckoutService` at placement, so a figure shown on a
screen can never become the figure that is charged.

### Order status machine

```
PLACED            → ACCEPTED | REJECTED | CANCELLED
ACCEPTED          → PREPARING | CANCELLED
PREPARING         → READY_FOR_PICKUP
READY_FOR_PICKUP  → RIDER_ASSIGNED
RIDER_ASSIGNED    → PICKED_UP
PICKED_UP         → ON_THE_WAY
ON_THE_WAY        → DELIVERED
DELIVERED, REJECTED, CANCELLED → terminal
```

`OrderService.changeStatus` is the only mutator of an order's status. It refuses any transition
outside this table, checks the actor is entitled to make it, appends exactly one
`OrderStatusHistory` entry, and notifies whoever needs to know. Status jumping is impossible
from any screen.

See [docs/architecture.md](docs/architecture.md) for the full picture.

---

## Project structure

```
JavaFX project/
├── pom.xml
├── build.cmd / test.cmd / run.cmd      convenience wrappers
├── README.md
├── implementation-plan.md
├── docs/                               requirements, architecture, use cases, testing,
│                                       demo script, limitations, future work
├── src/main/java/com/foodexpress/
│   ├── Main.java                       JavaFX Application
│   ├── Launcher.java                   plain entry point for the packaged jar
│   ├── config/AppConfig.java           composition root
│   ├── controller/                     auth, customer, restaurant, rider, admin, common
│   ├── model/                          entities and enums
│   ├── repository/                     storage contracts
│   ├── repository/inmemory/            the only implementations
│   ├── service/                        all business rules
│   ├── session/SessionManager.java     who is signed in
│   ├── data/                           DemoDataStore, DemoDataLoader, DemoDataResetter
│   ├── dto/                            values passed between service and controller
│   ├── validation/                     shared field rules
│   ├── exception/                      application exception hierarchy
│   └── util/                           money, dates, ids, navigation, dialogs
├── src/main/resources/com/foodexpress/
│   ├── fxml/                           one folder per role
│   └── css/                            app.css, components.css
└── src/test/java/com/foodexpress/      service, repository, validation and UI tests
```

---

## Prerequisites

- **JDK 21** (or newer)
- **Maven 3.8+**
- A desktop environment (this is a windowed application)

JavaFX itself is pulled in by Maven; nothing has to be installed separately.

> **Note for this machine:** JDK 21 and Maven were installed locally at
> `C:\Users\ASUS\tools\jdk-21.0.12.1+1` and `C:\Users\ASUS\tools\apache-maven-3.9.9`, and are
> **not** on the global `PATH`. The `build.cmd`, `test.cmd` and `run.cmd` wrappers set them for
> you, so use those unless you have your own Java 21 and Maven on the `PATH`.

---

## Build and run

Open a PowerShell prompt in the project folder.

### Using the wrappers (recommended on this machine)

```powershell
.\build.cmd      # mvn clean compile
.\test.cmd       # mvn clean test
.\run.cmd        # mvn javafx:run
```

### Using Maven directly (if Java 21 and Maven are on your PATH)

```powershell
mvn clean compile
mvn test
mvn javafx:run
```

### Final build

```powershell
mvn clean package
```

This produces `target/foodexpress.jar`.

No database command, connection string or environment variable is required.

---

## Demo login credentials

| Role | Email | Password |
|---|---|---|
| Customer | `customer@foodexpress.com` | `customer123` |
| Restaurant manager | `manager@foodexpress.com` | `manager123` |
| Rider | `rider@foodexpress.com` | `rider123` |
| Administrator | `admin@foodexpress.com` | `admin123` |

On the sign-in screen, clicking any of the four demo cards fills the form for you.

Additional seeded accounts, useful for demonstrating cross-role behaviour:

| Role | Email | Password | Notes |
|---|---|---|---|
| Customer | `rafid@foodexpress.com` | `customer123` | Second customer |
| Customer | `mim@foodexpress.com` | `customer123` | Third customer |
| Manager | `manager2@foodexpress.com` | `manager123` | Burger Station |
| Manager | `manager3@foodexpress.com` | `manager123` | Pizza Corner |
| Manager | `manager4@foodexpress.com` | `manager123` | Cafe Dhaka (closed) |
| Manager | `manager5@foodexpress.com` | `manager123` | Sultan's Kebab (awaiting approval) |
| Rider | `rider2@foodexpress.com` | `rider123` | Offline |
| Rider | `rider3@foodexpress.com` | `rider123` | Awaiting approval |

---

## Testing

```powershell
mvn clean test
```

**347 tests**, all passing. They cover sign-in and invalid sign-in, blocked accounts,
registration, role-based routing, cart arithmetic, the single-restaurant cart rule, quantity
validation, coupon calculation and minimum-order rules, order placement, valid status changes,
invalid status jumping, restaurant ownership, rider assignment, delivery completion, review
eligibility, demo-data reset, and the complete end-to-end demonstration flow.

A JavaFX test also loads **every FXML screen** through the real controller factory, so a broken
screen fails the build rather than surfacing during a demonstration.

See [docs/testing.md](docs/testing.md) for the breakdown.

---

## How the demo data works

```
Application starts
        │
        ▼
  DemoDataLoader runs
        │
        ├── users and restaurants loaded
        ├── menus and coupons loaded
        └── orders, riders and reviews loaded
        │
        ▼
Shared in-memory repositories
        │
        ▼
All four dashboards read and write the same data
        │
        ▼
Application closes → every change disappears
```

At startup, `DemoDataLoader` builds a realistic dataset entirely from Java code:

| | |
|---|---|
| Users | 12 (1 admin, 3 customers, 5 managers, 3 riders) |
| Restaurants | 5 across 5 cuisine categories (4 approved, 1 awaiting approval) |
| Menu categories | 17 |
| Menu items | 48 |
| Addresses | 6 |
| Coupons | 4 (3 active, 1 deactivated) |
| Orders | 11 covering 9 different statuses |
| Reviews | 5 |
| Notifications | 23 |
| Complaints | 3 |

Because every dashboard reads the same repositories:

- an order placed by the customer appears in the restaurant dashboard immediately
- it appears in the admin's order monitor immediately
- the admin can assign a rider to it
- the customer's tracking timeline updates as the restaurant and rider act

**But closing and restarting the application brings the original demo data back.** Nothing is
written to disk. The administrator can also restore the original dataset at any time with
**Reset demo data**.

---

## Known limitations

This is a demonstration of frontend and application logic, so a number of things are
deliberately simulated:

- **No persistence.** Every order placed, account registered and menu edit is lost when the
  application closes.
- **Payments are simulated.** No gateway is contacted, and no card details are ever requested,
  entered or stored. The checkout screen has an explicit option to simulate a declined payment.
- **No real GPS or maps.** Delivery times are estimates configured per restaurant; there is no
  live rider position.
- **No email, SMS or push.** Notifications are rows in memory shown on the notifications screen.
- **Single user at a time.** The application has one window and one session; the "other roles"
  are demonstrated by signing out and signing back in as someone else.
- **No image uploads.** Restaurants and dishes are represented by a colour and an emoji rather
  than photographs, so the project ships no third-party image assets.
- **Registration is customer-only.** Manager, rider and admin accounts come from the demo data.

The full list, with the reasoning behind each, is in [docs/limitations.md](docs/limitations.md).

---

## Documentation

| Document | What it covers |
|---|---|
| [docs/requirements.md](docs/requirements.md) | What the application must do, by role |
| [docs/architecture.md](docs/architecture.md) | Layering, data flow, status machine, threading |
| [docs/use-cases.md](docs/use-cases.md) | Use cases with steps and outcomes |
| [docs/testing.md](docs/testing.md) | Test strategy, coverage and exact results |
| [docs/demo-script.md](docs/demo-script.md) | A step-by-step script for demonstrating the app |
| [docs/limitations.md](docs/limitations.md) | What is simulated and why |
| [docs/future-work.md](docs/future-work.md) | What a production version would need |
| [implementation-plan.md](implementation-plan.md) | The phase-by-phase build plan |
