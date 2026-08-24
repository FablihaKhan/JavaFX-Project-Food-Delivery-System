# FoodExpress — Demonstration Script

A step-by-step run-through that shows every role and the whole order lifecycle in about ten
minutes. Each step says what to click and what to point out.

**Before you start**

```powershell
.\run.cmd
```

The splash screen appears, then the sign-in screen. Every demo account is listed on that
screen; clicking a card fills the form.

> Say once at the start: *"Everything here is demo data held in memory. Nothing is saved to a
> database, and closing the application brings the original data back."*

---

## Part 1 — The customer places an order

### 1. Sign in

Click the **CUSTOMER** card, then **Sign in**.

*Point out:* the sidebar shows the customer's own menu; the top-right shows who is signed in.

### 2. Browse restaurants

You land on **Browse restaurants** with four restaurant cards.

Demonstrate, in this order:

- Type `biryani` in the search box → the list narrows to Dhaka Biryani House.
- Clear it, then click the **Burgers** chip → only Burger Station.
- Click **All**, then tick **Open now** → Cafe Dhaka disappears, because its manager has it
  closed.
- Change the sort to **Lowest delivery fee** → the order changes.
- Click the **♡** on a card → it becomes **♥**, and the restaurant appears under
  **Favourites** in the sidebar.

*Point out:* all filtering and sorting is done by `RestaurantService`; the screen only renders
what it is handed.

### 3. Open a restaurant and add food

Click **Dhaka Biryani House**.

*Point out:* rating, delivery fee, minimum order and estimated time; the menu grouped into
four categories with chips that jump between them.

- Click **Add** on **Kacchi Biryani**, then again to add a second.
- Add **Borhani**.

### 4. Show the single-restaurant cart rule

Click **← Back to restaurants**, open **Burger Station**, and click **Add** on any burger.

*A dialog appears:* "Your cart currently holds food from Dhaka Biryani House…"

Click **Keep my cart**.

*Point out:* a FoodExpress cart holds food from one restaurant at a time. The rule lives in
`CartService`, which raises a specific exception the screen turns into this dialog.

### 5. The cart and a coupon

Click **Cart** in the sidebar.

- Use **+** and **−** to change a quantity, and watch the line total and the summary update.
- Click **Add note** on an item and type `Extra potato`.
- Click the **WELCOME20** chip.

*Point out:* the discount appears as a separate line and the total drops. WELCOME20 is 20% off
capped at BDT 150, so on a large order you can see the cap take effect — raise the quantity and
the discount stops growing at BDT 150.

Try **SAVE100** on a small cart to show it being refused with a clear reason about the
BDT 500 minimum.

### 6. Checkout and place the order

Click **Go to checkout**.

- Pick a delivery address (the customer has three).
- Leave **Cash on delivery** selected.
- Point at the **Simulate a declined payment** option and explain it exists so the failure path
  can be shown; leave it unticked.
- Click **Place order**.

*Point out:* the order number, the estimated delivery time, the payment status, and that the
totals on the success screen match the cart exactly — because `CheckoutService` recomputes
every figure rather than trusting the screen.

**Write the order number down** (for example FE-2012); you will follow it through the rest of
the demonstration.

### 7. Track it

Click **Orders** in the sidebar, then click the new order.

*Point out:* the timeline showing **Placed** as done and **Accepted** as the current step, with
the remaining steps greyed out. Also the **Cancel order** button, which is only offered while
the order is still cancellable.

---

## Part 2 — The restaurant prepares it

### 8. Sign in as the manager

**Sign out** → click the **RESTAURANT MANAGER** card → **Sign in**.

*Point out:* the same order is already there, with no restart — both dashboards read the same
in-memory repositories.

### 9. Accept and cook

The dashboard shows **Needs your attention** with your order in it. Click **Orders** in the
sidebar.

- Find your order number and click **Accept order**.
- The card redraws with a single **Start preparing** button. Click it.
- Now click **Mark ready for pickup**.

*Point out:* only the next legal transition is ever offered. `OrderService` checks the
transition table again regardless, so status jumping is impossible even if a screen were wrong.

### 10. Show the rest of the manager's tools (optional)

- **Menu** → click **Mark sold out** on a dish, then **Edit** to change its price.
- **Sales** → revenue, average order value, best sellers, completion rate.
- **Reviews** → the rating distribution and customer comments.
- **Profile** → toggle **Close restaurant**, then reopen it.

---

## Part 3 — The admin assigns a rider

### 11. Sign in as the administrator

**Sign out** → click the **ADMIN** card → **Sign in**.

*Point out:* the dashboard's **Waiting on you** panel, which now lists *"1 order needs a
rider"* alongside the pending restaurant, pending rider and open complaints.

### 12. Assign

Click **Assign riders**. Your order is listed with its pickup and drop-off.

Click **Assign a rider**, choose **Shakib Mahmud**, and confirm.

*Point out:* the order moves to `RIDER_ASSIGNED`, the rider and the customer are both notified,
and the order leaves the waiting list.

### 13. Show the rest of the admin's tools (optional)

- **Orders** → filter the whole platform by status or restaurant.
- **Users** → block an account, then unblock it. Explain that a blocked user cannot sign in.
- **Restaurants** → approve **Sultan's Kebab**; it becomes visible to customers immediately.
- **Riders** → approve the pending rider, or suspend one and watch them go offline.
- **Coupons** → deactivate a coupon and explain it stops applying at checkout at once.
- **Complaints** → resolve one with a note; the customer is notified.
- **Analytics** → revenue per restaurant, order outcomes, rider performance.

---

## Part 4 — The rider delivers

### 14. Sign in as the rider

**Sign out** → click the **RIDER** card → **Sign in**.

*Point out:* the online switch, the earnings tiles, and **Your current delivery** showing the
job just assigned, with pickup, drop-off, the customer's note and what to collect in cash.

> The demo rider already has a seeded delivery in progress. Yours is the one whose order number
> you wrote down; use **History** if you need to tell them apart.

### 15. Deliver

- Click **Accept delivery**.
- Click **Mark picked up**.
- Click **Mark on the way**.
- Click **Mark delivered**, and confirm the cash collection.

*Point out:* the earnings tile grows by this delivery's fee plus the flat bonus, and the
delivery count goes up.

Click **History** and **Earnings** to show the record and the per-delivery breakdown.

---

## Part 5 — The customer reviews it

### 16. Sign back in as the customer

**Sign out** → **CUSTOMER** card → **Sign in** → **Orders** → open your order.

*Point out:* the timeline is now complete — eight steps, each with a real timestamp recorded
when it actually happened. The payment has become **PAID**, because cash on delivery settles
when the rider completes the delivery.

### 17. Leave the reviews

- Click **Review the restaurant**, pick 5 stars, write a comment, submit.
- Click **Review the rider**, pick 5 stars, submit.

*Point out:* both buttons disappear afterwards. An order can be reviewed once for the
restaurant and once for the rider, and only when it has been delivered.

Optionally, open **Notifications** to show the trail of updates the customer received at each
step.

---

## Part 6 — The admin closes the loop

### 18. Updated analytics

**Sign out** → **ADMIN** → **Analytics**.

*Point out:* the delivered count, the gross revenue and the restaurant's revenue bar have all
grown by exactly the order you followed. Nothing is cached — the figures are recomputed from
the live orders whenever the screen opens.

### 19. Reset the demo data

Go to **Dashboard** and click **Reset demo data**, then confirm.

*Point out:* every dashboard is back to how it looked at startup. Your order is gone, the
reviews are gone, and the blocked user is unblocked. The demo can be run again from a clean
state without restarting the application.

---

## Talking points to close on

- **One shared dataset.** Four dashboards, one set of in-memory repositories. That is why a
  customer's order appears instantly for the manager, the admin and the rider.
- **The rules live in services.** Screens never compute a total, never set an order status and
  never decide who may do what. That is why the same rules hold no matter which screen you use.
- **Money is exact.** Every amount is a `BigDecimal` at two decimal places. The total shown in
  the cart is recomputed at checkout, so what the customer sees is what they are charged.
- **Nothing is persisted.** Closing the application discards everything, which is exactly what
  a demonstration build should do.
