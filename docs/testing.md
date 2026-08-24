# FoodExpress — Testing

## Summary

```
mvn clean test
```

```
Tests run: 347, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Recorded on a `mvn clean package` run against JDK 21.0.12 and Maven 3.9.9. The figure above is
the real output, not an estimate.

---

## Strategy

**JUnit 5, no mocking framework.** Every test builds a real object graph over a fresh
in-memory data store. Because the whole application is in-memory by design, a "unit" test and
an "integration" test cost the same, so the tests exercise the real services rather than
stand-ins. What a test proves is therefore what the application actually does.

**Every test is isolated.** `TestFixture` creates a new `DemoDataStore`, a new `IdGenerator`
and a new set of repositories per test, then loads the demo data. `ServiceFixture` layers the
full service graph on top — the same wiring `AppConfig` performs at runtime, minus JavaFX. No
test can see another test's data, so they can run in any order.

**The UI is tested too.** `FxmlLoadTest` starts a real JavaFX toolkit and loads every screen in
the registry through the real controller factory, with an appropriate user signed in. That
turns a broken screen into a failing build rather than something discovered mid-demonstration.
Where no toolkit is available (a headless build agent), those tests skip rather than fail.

---

## What is covered

### Required by the specification

| Requirement | Where |
|---|---|
| Login | `AuthServiceTest.SuccessfulLogin` |
| Invalid login | `AuthServiceTest.FailedLogin` |
| Role-based navigation | `AuthServiceTest.RoleRouting`, `FxmlLoadTest.dashboardsLoad` |
| Cart calculation | `CartServiceTest.Totals` |
| Cross-restaurant cart prevention | `CartServiceTest.SingleRestaurantRule` |
| Quantity validation | `CartServiceTest.Quantity`, `ValidatorsTest` |
| Coupon calculation | `CartServiceTest.Coupons`, `CheckoutServiceTest.Money` |
| Coupon minimum-order validation | `CartServiceTest.Coupons.minimumOrderIsEnforced` |
| Order placement | `CheckoutServiceTest` |
| Valid status changes | `OrderServiceTest.ValidChanges` |
| Invalid status jumping | `OrderServiceTest.InvalidChanges` |
| Restaurant ownership | `RestaurantOwnershipTest`, `MenuServiceTest.Ownership` |
| Rider assignment | `AdminServiceTest.Assignment`, `RiderServiceTest` |
| Delivery completion | `RiderServiceTest.Completion` |
| Review eligibility | `ReviewServiceTest.Eligibility`, `ReviewServiceTest.OneEach` |
| Demo data reset | `DemoDataResetterTest`, `AdminServiceTest.Reset` |

### Test classes

| Class | Focus |
|---|---|
| `MoneyUtilTest` | Scale, rounding, null safety, caps, formatting |
| `ValidatorsTest` | Email, password, phone, quantity, rating, amount rules |
| `DemoDataLoaderTest` | Every required demo-data count, integrity of the seeded dataset |
| `InMemoryRepositoryTest` | Encapsulation, map/list consistency, every query method |
| `DemoDataResetterTest` | Counts restored, ids rewound, bound lists survive, idempotent |
| `AuthServiceTest` | Sign-in, blocked accounts, registration, sign-out, password, profile |
| `RestaurantServiceTest` | Visibility, search, filters, sorting, favourites |
| `MenuServiceTest` | Reading a menu, item and category editing, ownership |
| `CartServiceTest` | Adding, the single-restaurant rule, quantity, totals, coupons |
| `CheckoutServiceTest` | Placement, immutable snapshots, money, payment, refusals |
| `OrderServiceTest` | The transition table, entitlement, cancellation, effects |
| `RestaurantOwnershipTest` | A manager can only ever touch their own restaurant |
| `AdminServiceTest` | Blocking, approvals, assignment, complaints, reset |
| `RiderServiceTest` | Availability, the delivery lifecycle, isolation, earnings |
| `ReviewServiceTest` | Eligibility, one review per target, rating effects |
| `DemoFlowTest` | The complete twelve-step demonstration flow, end to end |
| `FxmlLoadTest` | Every FXML screen loads and builds its controller |

---

## Notable cases

Some tests exist because they caught a real defect during the build:

**A coupon that stops qualifying must block checkout, not silently vanish.**
`CheckoutServiceTest.couponNoLongerApplicable` deactivates a coupon between the cart screen and
placement. The first implementation recomputed the totals first, which quietly dropped the
coupon and would have charged the customer more than the cart had shown them. `CheckoutService`
now validates the coupon *before* recomputing, so the customer gets a refusal they can see.

**A bound observable view must survive a demo-data reset.**
`DemoDataResetterTest.observableListInstancesSurvive` asserts the view handed to a screen is
the same instance after a reset. The first implementation built a fresh unmodifiable wrapper on
every call; the views are now created once and reused.

**Every screen must load.** `FxmlLoadTest.everyScreenLoads` walks the whole `FxmlView`
registry. It caught an FXML file whose comment contained a double hyphen — illegal in XML — that
would otherwise have shown an error pane during a demonstration.

**Order history must be immune to later menu edits.**
`CheckoutServiceTest.laterMenuEditsDoNotRewriteHistory` renames and reprices a dish after an
order containing it was placed, and asserts the order is untouched.

**A rider must still be paid on a free-delivery order.**
`RiderServiceTest.freeDeliveryStillPays` places an order with `FREEDEL`, which zeroes the
customer's delivery fee, and asserts the rider's earning falls back to the minimum base.

---

## The end-to-end flow

`DemoFlowTest.endToEnd` runs the complete specification flow in one test:

1. Customer signs in
2. Selects a restaurant and food
3. Applies a coupon (and the discount cap is checked exactly)
4. Places the order (and the charged total is checked against the cart)
5. Restaurant manager signs in and sees it **without a restart**, and accepts it
6. Manager moves it to `PREPARING`, then `READY_FOR_PICKUP`
7. Admin assigns a rider
8. Rider accepts, marks `PICKED_UP` and `ON_THE_WAY`
9. Rider marks `DELIVERED` — the cash payment settles and the earning is credited
10. Customer views the eight-step timeline and submits both reviews
11. Admin sees the updated analytics reflecting exactly this order
12. Admin resets the demo data and the order is gone

`DemoFlowTest.crossRoleVisibility` separately proves that closing a restaurant, marking a dish
sold out and blocking an account each take effect for the other roles immediately.

---

## Running a subset

```powershell
mvn test -Dtest=CartServiceTest
mvn test -Dtest=OrderServiceTest#fullLifecycle
mvn test -Dtest=DemoFlowTest
```

---

## What is not tested

- **Pixel-level appearance.** The tests confirm every screen loads, lays out and renders real
  data (for example that the browse screen produced restaurant cards), but not that it looks
  right. Appearance was verified by rendering each dashboard to an image during development.
- **Simulated user input.** There is no click-driven UI automation; controllers are thin by
  design, and the rules they call are covered directly.
- **Concurrency.** The application is single-user and effectively single-threaded; the only
  background work is the splash delay and the simulated payment pause, both of which apply
  their results on the JavaFX thread.
