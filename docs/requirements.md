# FoodExpress — Requirements

## 1. Purpose

FoodExpress is a **desktop demonstration** of a food-ordering and delivery platform. It exists
to show application logic and user interface work across four roles, not to run a real service.

### In scope

- Four role-specific dashboards in one JavaFX application
- The complete order lifecycle from browsing to review
- Realistic demo data, loaded from Java code at startup
- Business rules enforced in a service layer, with tests

### Explicitly out of scope

- Any database, JDBC, ORM or external backend
- Real payments, real GPS or maps, real email, SMS or push notifications
- Multi-user or networked operation
- Persistence of any kind between runs

---

## 2. Constraints

| Constraint | Detail |
|---|---|
| Language | Java 21 |
| UI | JavaFX 21, FXML, CSS |
| Build | Maven |
| Storage | In-memory only, Java collections and `ObservableList` |
| Passwords | Hashed with BCrypt |
| Logging | SLF4J with Logback |
| Testing | JUnit 5 |
| Architecture | MVC, repository pattern, service layer |
| Money | `BigDecimal` only; `float` and `double` never used for money |
| Forbidden | PostgreSQL, MySQL, SQLite, JDBC, Hibernate, JPA, Spring, REST APIs, real payment gateways, real GPS or maps, Lombok, Java preview features, SQL files, database dependencies in `pom.xml` |

---

## 3. Roles

| Role | Who they are |
|---|---|
| `CUSTOMER` | Orders food and tracks delivery |
| `RESTAURANT_MANAGER` | Runs exactly one restaurant |
| `RIDER` | Delivers orders |
| `ADMIN` | Oversees the whole platform |

---

## 4. Functional requirements

### 4.1 Authentication

| # | Requirement |
|---|---|
| A1 | A user signs in with an email address and password |
| A2 | The password is verified with BCrypt against a stored hash; no plain password is ever stored |
| A3 | An unknown email and a wrong password produce the same message, so the screen cannot be used to discover which accounts exist |
| A4 | A blocked account cannot sign in, and is told why |
| A5 | Signing in routes the user to the dashboard for their role |
| A6 | A customer can register a new account, which lives for the current run only |
| A7 | Registration refuses a duplicate email, a mismatched confirmation, or an invalid name, email, phone or password |
| A8 | A user can sign out, which returns them to the sign-in screen |
| A9 | The sign-in screen shows the demo accounts and fills the form when one is clicked |

### 4.2 Customer

| # | Requirement |
|---|---|
| C1 | Browse approved restaurants as cards, showing rating, delivery fee, minimum order, estimated time and open/closed state |
| C2 | Search by name, cuisine, area or description |
| C3 | Filter by cuisine category, by open-only, and by favourites |
| C4 | Sort by recommendation, rating, delivery fee, delivery time or name |
| C5 | A restaurant awaiting approval is never visible to a customer |
| C6 | Open a restaurant and see its menu grouped into categories |
| C7 | An unavailable item is shown as sold out and cannot be added |
| C8 | Add an item to the cart, change its quantity, add a note, remove it |
| C9 | Quantity is never less than 1; the minus control at 1 removes the line |
| C10 | A cart holds food from one restaurant only; adding from another asks whether to clear the cart |
| C11 | Nothing can be added from a closed or unapproved restaurant |
| C12 | Apply a coupon and see the discount, delivery fee, service fee and total |
| C13 | A coupon that no longer qualifies stops discounting rather than silently applying |
| C14 | An order below the restaurant's minimum cannot be checked out, and the shortfall is shown |
| C15 | Choose a saved address and a simulated payment method at checkout |
| C16 | Placing an order clears the cart, generates a unique order number, records a `PLACED` history entry, creates a payment, and notifies the customer and the restaurant |
| C17 | Track an active order on a visual timeline with an estimated delivery time |
| C18 | View order history and full order details |
| C19 | Cancel an order only while it is `PLACED` or `ACCEPTED` |
| C20 | Review a delivered order once for the restaurant and once for the rider |
| C21 | Favourite and unfavourite restaurants |
| C22 | Read notifications and mark them read |
| C23 | Edit the profile, change the password, and manage delivery addresses |

### 4.3 Restaurant manager

| # | Requirement |
|---|---|
| R1 | See a dashboard of their own restaurant only |
| R2 | View and edit the restaurant profile, including fees and timings |
| R3 | Open or close the restaurant, which customers see immediately |
| R4 | Add, rename and remove menu categories |
| R5 | Add, edit and remove menu items |
| R6 | Mark an item available or sold out |
| R7 | See incoming orders |
| R8 | Accept or reject an order; rejection requires a confirmation and a reason |
| R9 | Move an accepted order to `PREPARING` |
| R10 | Move a preparing order to `READY_FOR_PICKUP` |
| R11 | Only the legal next transitions are offered |
| R12 | View a sales summary: orders, revenue, average order value, discounts, completion rate, best sellers |
| R13 | Read customer reviews with a rating distribution |
| R14 | A manager can never see or change another restaurant's data |

### 4.4 Rider

| # | Requirement |
|---|---|
| D1 | Go online or offline |
| D2 | A rider who is not approved, or is blocked, cannot go online |
| D3 | See the delivery assigned to them, with pickup, drop-off, items, notes and what to collect |
| D4 | Accept the assignment before collecting |
| D5 | Mark the order `PICKED_UP`, then `ON_THE_WAY`, then `DELIVERED` |
| D6 | On delivery: the delivered time is set, earnings are credited, a cash payment becomes `PAID`, a history entry is added, and the customer and restaurant are notified |
| D7 | A rider can never act on another rider's assignment |
| D8 | View delivery history and demo earnings |

### 4.5 Administrator

| # | Requirement |
|---|---|
| M1 | See a platform dashboard of users, restaurants, riders, orders by status and revenue |
| M2 | See what needs attention: orders without a rider, pending approvals, open complaints |
| M3 | List and search every account |
| M4 | Block and unblock an account; a blocked user cannot sign in |
| M5 | The last active administrator cannot be blocked |
| M6 | Approve or reject a restaurant; only approved restaurants are visible to customers |
| M7 | Approve or suspend a rider; a suspended rider is taken offline at once |
| M8 | Monitor every order, filterable by status and restaurant |
| M9 | Assign an online, approved rider to an order that is `READY_FOR_PICKUP` |
| M10 | Assignment creates a `DeliveryAssignment`, sets the order's rider, moves it to `RIDER_ASSIGNED`, adds history, and notifies the rider and the customer |
| M11 | Create, edit, activate and deactivate coupons |
| M12 | Read and resolve complaints, notifying the customer |
| M13 | View analytics: revenue per restaurant, order outcomes, rider performance |
| M14 | Reset all demo data to the original dataset, behind a confirmation |

---

## 5. Business rules

### 5.1 Order status

Only these transitions are legal:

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

- Status jumping is refused.
- Every status change appends exactly one `OrderStatusHistory` entry.
- Every status change that matters notifies the customer, the restaurant or the rider.
- A customer may only cancel; a manager may only make restaurant transitions; a rider may only
  make rider transitions; an administrator may make any legal transition.

### 5.2 Money

- Every monetary value is a `BigDecimal` at two decimal places, `HALF_UP`.
- `float` and `double` are never used for money.
- Cart and order totals are recomputed in the service layer, never taken from a screen.
- `OrderItem` stores the item name and unit price as a snapshot taken at placement.

Fee model:

| Component | Rule |
|---|---|
| Subtotal | Sum of `unitPrice × quantity` |
| Discount | From `CouponService`, capped by the coupon's maximum |
| Delivery fee | Per restaurant; zeroed by a free-delivery coupon |
| Service fee | 5% of subtotal, capped at BDT 30 |
| Grand total | `subtotal − discount + delivery + service`, floored at zero |

### 5.3 Coupons

| Code | Rule |
|---|---|
| `WELCOME20` | 20% off, capped at BDT 150 |
| `SAVE100` | BDT 100 off, minimum order BDT 500 |
| `FREEDEL` | Removes the delivery fee, minimum order BDT 300 |

A coupon is validated by `CouponService` every time a total is computed, and again at checkout.
A discount never exceeds the value of the food.

### 5.4 Payment

- All payments are simulations. No gateway is contacted.
- Card details are never requested, entered or stored.
- Cash on delivery stays `PENDING` until the rider marks the order delivered, then becomes `PAID`.
- Card and mobile-banking simulations settle at checkout.
- A demo option deliberately fails a card payment, and no order is created when it does.

### 5.5 Reviews

- Only a `DELIVERED` order can be reviewed.
- Only the customer who placed the order may review it.
- An order accepts at most one restaurant review and one rider review.
- A rider review requires that a rider actually carried the order.
- A review folds into the restaurant's or rider's running average rating.

---

## 6. Data requirements

Loaded by `DemoDataLoader` at startup, and restored by `DemoDataResetter`:

| Entity | Required | Actual |
|---|---|---|
| Administrators | 1 | 1 |
| Customers | 3 | 3 |
| Restaurant managers | 3 | 5 |
| Restaurants | 3 | 5 |
| Riders | 2 | 3 |
| Restaurant categories | 4 | 5 |
| Menu categories per restaurant | 3–5 | 3–4 |
| Menu items per restaurant | ≥ 8 | 8–11 (48 total) |
| Customer addresses | 4 | 6 |
| Coupons | 3 | 4 |
| Orders | 8 | 11 |
| Delivered orders | 3 | 3 |
| Active orders | 2 | 6 |
| Reviews, notifications, complaints, rider history, sales data | Present | 5 / 23 / 3 / yes / derived |

The named demo restaurants — Dhaka Biryani House, Burger Station and Pizza Corner — and the
sample menu items from the specification are all present.

---

## 7. Non-functional requirements

| # | Requirement |
|---|---|
| N1 | Main window usable at 1100×700 or larger |
| N2 | Dashboards use a `BorderPane` with one reusable sidebar |
| N3 | Restaurants and menu items are shown as cards; management screens use `TableView` |
| N4 | Lists scroll, and use `FlowPane` or `GridPane` where appropriate |
| N5 | Loading, empty and error states exist wherever a list can be empty or fail |
| N6 | Cancellation, rejection and reset ask for confirmation |
| N7 | A background `Task` is used only for simulated long-running work |
| N8 | The JavaFX thread is never blocked for a perceptible time |
| N9 | Every FXML file loads without errors |
| N10 | Branding is original; no third-party logos or proprietary assets are used |
| N11 | The colour scheme is red/pink with white and neutral surfaces |
