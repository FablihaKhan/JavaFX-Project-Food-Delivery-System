# FoodExpress — Limitations

FoodExpress is a demonstration of frontend and application logic. A number of things are
simulated on purpose. This document lists each one, what actually happens instead, and why.

---

## 1. Nothing is persisted

**What happens:** all data lives in Java collections for the duration of one run. Closing the
application discards every order placed, account registered, menu edit, review and approval.
Starting it again reloads the original demo dataset.

**Why:** the project brief rules out any database, JDBC, ORM or backend. In-memory storage
keeps the demonstration self-contained — no setup, no connection string, no migration — and
makes the application start instantly on any machine with Java.

**What this costs:** the application cannot be used for anything real, and two people cannot
share data. The administrator's **Reset demo data** action makes the transience explicit rather
than hiding it.

---

## 2. Payments are simulated

**What happens:** choosing a payment method creates a `Payment` record with a locally generated
reference such as `TXN-DEMO-100004`. Card and mobile-banking options settle immediately; cash
on delivery settles when the rider marks the order delivered. The checkout screen has an
explicit **Simulate a declined payment** option so the failure path can be shown.

**No card details are ever requested, entered or stored** — there is no card number field
anywhere in the application, by design.

**Why:** integrating a real gateway would mean handling real money and real card data, which is
out of scope and would make the project unsafe to hand around.

---

## 3. No GPS, maps or live rider position

**What happens:** delivery times are estimates configured per restaurant (preparation time plus
travel time). The rider's screen shows the pickup and drop-off addresses as text. The
customer's timeline shows which stage the order has reached, not where the rider is.

**Why:** a real map needs a paid API key, a network connection and location permissions. The
brief rules out real GPS and Google Maps.

---

## 4. Notifications stay inside the application

**What happens:** a notification is a row in memory, shown on the notifications screen of
whoever it is addressed to. Nothing is emailed, texted or pushed.

**Why:** email and SMS need external services and credentials. In-app notifications still
demonstrate the important part — that the right people are told at the right moment.

---

## 5. One user at a time

**What happens:** the application has one window and one session. To show a different role you
sign out and sign back in as someone else. All four roles share the same in-memory data, so a
change made as one role is visible when you sign in as another.

**Why:** the brief asks for a single desktop application, not a client-server system. This is
also what makes the cross-role demonstration convincing: the same running process holds the
data, so there is no synchronisation to explain away.

---

## 6. No image assets

**What happens:** restaurants are shown as a coloured gradient banner with an emoji, and dishes
as a tinted thumbnail with an emoji. There are no photographs anywhere.

**Why:** using real food photography would mean shipping third-party assets with unclear
licensing, and the brief explicitly forbids copying Foodpanda's logos or proprietary assets.
All branding in FoodExpress is original.

---

## 7. Registration is customer-only

**What happens:** the sign-up screen creates customer accounts. Restaurant manager, rider and
administrator accounts come from the demo data.

**Why:** in a real platform those accounts are created through an onboarding process with
verification and approval, which is beyond a demonstration. The approval half of that flow *is*
demonstrated: the demo data includes a restaurant and a rider awaiting approval, and the
administrator can approve or reject them.

---

## 8. Registered accounts do not survive a restart

**What happens:** an account created through the sign-up screen works for the rest of the
session and then disappears.

**Why:** a consequence of limitation 1. The registration screen says so explicitly, so nobody
is surprised.

---

## 9. Reporting is computed live, with no history

**What happens:** every figure on every dashboard is recomputed from the current orders when
the screen opens. There is no stored daily total, no trend over time, and no date-range picker.

**Why:** with no persistence there is no history to trend against. Recomputing also guarantees
the numbers can never be stale, which matters more in a demonstration than charting.

---

## 10. Searching and filtering are linear scans

**What happens:** searching restaurants or filtering orders walks the whole collection.

**Why:** the demo dataset is small — dozens of records — so a scan is instant and the code stays
readable. A production version would index or push the query into a database.

---

## 11. The demo dataset is fixed

**What happens:** the same 12 users, 5 restaurants, 48 menu items and 11 orders load every
time. Timestamps are relative to the moment the application starts, so an order that was
"6 days ago" is always 6 days ago.

**Why:** a predictable dataset makes a demonstration repeatable, and makes the tests
deterministic.

---

## 12. No accessibility or internationalisation work

**What happens:** the interface is English-only, with the currency fixed to BDT. Keyboard
navigation is whatever JavaFX provides by default; there is no screen-reader labelling and no
high-contrast theme.

**Why:** out of scope for the brief. Both would be necessary before real use, and are listed in
[future-work.md](future-work.md).

---

## 13. No click-driven UI test automation

**What happens:** the tests cover every business rule directly, and a JavaFX test loads every
screen and checks it renders real data. There is no test that simulates clicking through the
interface.

**Why:** the controllers are deliberately thin — they read services and render results — so the
rules they call are what is worth testing. UI automation would need an extra framework for
comparatively little added confidence. Visual appearance was checked by rendering each
dashboard to an image during development.

---

## 14. Minor behavioural simplifications

| Simplification | What a real system would do |
|---|---|
| A rider's earning is the delivery fee plus a flat BDT 20 bonus | Distance, time of day, surge and weekly incentives |
| The service fee is 5% of the subtotal capped at BDT 30 | A negotiated commission structure per restaurant |
| A coupon has no per-customer usage limit | Limits per customer, per period, and first-order-only rules |
| Delivery estimates are static per restaurant | Live estimates from distance, traffic and kitchen load |
| An admin assigns riders by hand | Automatic dispatch by proximity and workload |
| Reviews cannot be edited or deleted | Editing windows, moderation and reporting |
| A customer's cart is discarded if they are blocked | The same, plus refunds for orders in flight |
