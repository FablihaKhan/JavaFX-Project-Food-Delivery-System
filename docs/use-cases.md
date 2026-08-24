# FoodExpress — Use Cases

Each use case lists its actor, what must already be true, the main path, what happens
otherwise, and what is true afterwards.

---

## UC-01 Sign in

**Actor:** any user
**Preconditions:** the application is running and showing the sign-in screen

**Main path**
1. The user enters an email address and password, or clicks a demo account card.
2. `AuthService` normalises the email and verifies the password with BCrypt.
3. The account is checked for a block.
4. `SessionManager` records the user.
5. `Navigator` opens the shared shell, whose sidebar is built for that role.

**Alternatives**
- *Malformed input* — a `ValidationException` is shown inline; nothing is submitted.
- *Wrong password or unknown email* — the same message, "Incorrect email address or password",
  so the screen cannot be used to discover which accounts exist.
- *Blocked account* — the user is told the account was blocked by an administrator.

**Postconditions:** a session exists and the user is on their own dashboard.

---

## UC-02 Register as a customer

**Actor:** a prospective customer
**Preconditions:** on the sign-in screen

**Main path**
1. The user opens **Create a customer account** and fills in name, mobile, email and password,
   optionally with an address.
2. `AuthService` validates every field and checks the email is not taken.
3. The password is hashed with BCrypt; the plain value is discarded.
4. The account is stored, a welcome notification is created, and the user is signed in.

**Alternatives**
- *Email already registered* — refused, with a suggestion to sign in instead.
- *Passwords do not match, or a field is invalid* — refused with the specific reason.

**Postconditions:** the customer exists **for this run only** and is signed in.

---

## UC-03 Browse and filter restaurants

**Actor:** customer
**Preconditions:** signed in as a customer

**Main path**
1. The browse screen asks `RestaurantService` for the approved restaurants.
2. The customer types a search term, picks a cuisine chip, ticks **Open now** or
   **Favourites**, and chooses a sort order.
3. The service applies every active filter together and returns a sorted list.
4. The screen renders restaurant cards.

**Alternatives**
- *Nothing matches* — an empty state offers **Clear filters**.
- *A restaurant is awaiting approval* — it is never returned, whatever the filter.

**Postconditions:** none; browsing changes nothing.

---

## UC-04 Add food to the cart

**Actor:** customer
**Preconditions:** viewing a restaurant's menu

**Main path**
1. The customer clicks **Add** on an available item.
2. `CartService` checks the restaurant is approved and open and the item is available.
3. The item is added, or merged with an existing line for the same dish.
4. The cart is bound to that restaurant.

**Alternatives**
- *The cart already holds another restaurant's food* — `CartService` raises a
  cross-restaurant conflict; the screen asks whether to clear the cart and start again. Only if
  the customer confirms is the cart emptied and the item added.
- *The item is sold out, or the restaurant has closed* — refused with the reason.

**Postconditions:** the cart holds the item and is bound to exactly one restaurant.

---

## UC-05 Apply a coupon

**Actor:** customer
**Preconditions:** the cart is not empty

**Main path**
1. The customer types a code or clicks a coupon chip.
2. `CouponService` looks the code up and checks it is active, not expired, and that the
   subtotal meets its minimum.
3. It computes the discount, capped where the coupon says so, and never more than the food.
4. The cart records the code, and the totals are recomputed.

**Alternatives**
- *Unknown, inactive or expired code* — refused with a message beside the field.
- *Below the minimum order* — refused, stating the minimum and the current subtotal.
- *The cart later stops qualifying* — the coupon stops discounting rather than silently
  applying, and is dropped from the cart.

**Postconditions:** the displayed total reflects the coupon, or no coupon at all.

---

## UC-06 Place an order

**Actor:** customer
**Preconditions:** the cart is not empty and meets the restaurant's minimum

**Main path**
1. The customer chooses an address and a simulated payment method and clicks **Place order**.
2. `CheckoutService` re-checks the restaurant is open and every item still available.
3. It re-validates the coupon, then recomputes every figure from the cart.
4. It builds the order, copying each line's name and price into an immutable `OrderItem`.
5. It records a `PLACED` history entry and creates the payment.
6. For a card or mobile-banking simulation the payment settles immediately; cash stays pending.
7. The cart is cleared and the customer and restaurant are notified.

**Alternatives**
- *Empty cart, no address, or no payment method* — refused with the specific reason.
- *Below the minimum order* — refused, stating the shortfall.
- *The restaurant closed, or an item sold out, since the cart screen* — refused, and the cart
  is left intact.
- *The coupon stopped qualifying* — refused rather than quietly charging more.
- *The demo failure option is ticked* — the payment is declined, **no order is created**, and
  the cart survives.

**Postconditions:** an order exists in `PLACED`, visible to the customer, the restaurant and
the administrator immediately.

---

## UC-07 Accept or reject an order

**Actor:** restaurant manager
**Preconditions:** an order for their restaurant is `PLACED`

**Main path**
1. The manager opens **Orders** and finds the order.
2. They click **Accept order**.
3. `OrderService` checks the transition, checks the manager owns the restaurant, applies
   `ACCEPTED`, appends history and notifies the customer.

**Alternatives**
- *Reject* — a confirmation is required and a reason is collected. The order moves to
  `REJECTED`, and the customer is told with the reason.
- *The order belongs to another restaurant* — refused.

**Postconditions:** the order is `ACCEPTED` or `REJECTED`, with a history entry either way.

---

## UC-08 Prepare and hand over an order

**Actor:** restaurant manager
**Preconditions:** the order is `ACCEPTED`

**Main path**
1. The manager clicks **Start preparing** → the order becomes `PREPARING`.
2. When the food is packed they click **Mark ready for pickup** → `READY_FOR_PICKUP`.
3. Each change appends history and notifies the customer.

**Alternatives**
- *Any other transition* — not offered on screen, and refused by `OrderService` if attempted.

**Postconditions:** the order appears in the administrator's rider-assignment queue.

---

## UC-09 Manage the menu

**Actor:** restaurant manager
**Preconditions:** signed in as a manager

**Main path**
1. The manager opens **Menu**, which shows their own categories and items.
2. They add a category, then add an item to it with a name, description, price, icon and flags.
3. They edit an item, or mark it sold out, or remove it.
4. `MenuService` validates every field and checks the item belongs to their restaurant.

**Alternatives**
- *A duplicate category name in the same restaurant* — refused.
- *Deleting a category* — a confirmation states how many items go with it.
- *Another restaurant's item or category* — refused.
- *No categories yet* — adding an item asks for a category first.

**Postconditions:** customers browsing right now see the change immediately.

---

## UC-10 Assign a rider

**Actor:** administrator
**Preconditions:** an order is `READY_FOR_PICKUP` and at least one rider is approved and online

**Main path**
1. The administrator opens **Assign riders** and sees the waiting orders.
2. They click **Assign a rider** and choose from the available riders.
3. `RiderService` creates a `DeliveryAssignment` with the rider's earning.
4. The order records the rider and moves to `RIDER_ASSIGNED` through `OrderService`.
5. History is appended, and the rider, customer and restaurant are notified.

**Alternatives**
- *The order is not ready* — refused, stating its actual status.
- *The rider is offline, suspended or blocked* — refused.
- *The order already has a rider* — refused.
- *No rider is available* — the button is disabled and the count is shown in red.

**Postconditions:** the order is `RIDER_ASSIGNED` and has left the waiting queue.

---

## UC-11 Deliver an order

**Actor:** rider
**Preconditions:** an assignment exists for this rider

**Main path**
1. The rider clicks **Accept delivery**.
2. At the restaurant they click **Mark picked up** → `PICKED_UP`.
3. On the road they click **Mark on the way** → `ON_THE_WAY`.
4. At the door they click **Mark delivered** and confirm → `DELIVERED`.
5. On delivery: the delivered time is recorded, the earning is credited, the delivery count
   grows, a cash payment becomes `PAID`, and the customer and restaurant are notified.

**Alternatives**
- *Collecting before accepting* — refused.
- *Another rider's delivery* — refused at every step.
- *Skipping a stage* — not offered, and refused by `OrderService`.

**Postconditions:** the order is `DELIVERED`, paid, and reviewable by the customer.

---

## UC-12 Track an order

**Actor:** customer
**Preconditions:** the customer has an order

**Main path**
1. The customer opens **Orders** and selects one.
2. The screen builds a timeline from the order's own status history.
3. Completed steps show a tick and their real timestamp; the current step is highlighted;
   later steps are greyed out.
4. An estimated delivery time is shown while the order is active.

**Alternatives**
- *Cancelled or rejected* — the timeline shows what actually happened rather than the normal
  route, and a notice explains why it ended.

**Postconditions:** none; tracking changes nothing.

---

## UC-13 Cancel an order

**Actor:** customer
**Preconditions:** the order is `PLACED` or `ACCEPTED` and belongs to this customer

**Main path**
1. The customer clicks **Cancel order** on the details screen.
2. A confirmation is required, and a reason is collected.
3. `OrderService` checks eligibility and ownership, applies `CANCELLED`, appends history, and
   notifies the customer and the restaurant.

**Alternatives**
- *The kitchen has already started* — refused, explaining the order can no longer be cancelled.
- *Someone else's order* — refused.

**Postconditions:** the order is `CANCELLED` and has left every active list.

---

## UC-14 Review a delivered order

**Actor:** customer
**Preconditions:** the order is `DELIVERED` and belongs to this customer

**Main path**
1. The customer opens the order and clicks **Review the restaurant**.
2. They pick a star rating and optionally write a comment, then submit.
3. `ReviewService` re-checks eligibility, stores the review, folds the score into the
   restaurant's running average, and notifies the manager.
4. They repeat with **Review the rider**.

**Alternatives**
- *No rating chosen* — refused.
- *Already reviewed that target* — the button is not offered, and the service refuses anyway.
- *Not delivered, or someone else's order* — refused.
- *No rider carried the order* — the rider review is not offered.

**Postconditions:** the order carries up to two reviews, and the ratings are updated.

---

## UC-15 Block or unblock an account

**Actor:** administrator
**Preconditions:** signed in as an administrator

**Main path**
1. The administrator opens **Users**, searches or filters by role, and clicks **Block**.
2. A confirmation is required.
3. `AdminService` sets the status, takes a blocked rider offline, discards a blocked
   customer's cart, and notifies the account.

**Alternatives**
- *The last active administrator* — refused, so the demo cannot lock itself out.
- *Unblock* — restores access immediately, with no confirmation needed.

**Postconditions:** a blocked user can no longer sign in.

---

## UC-16 Approve a restaurant or a rider

**Actor:** administrator
**Preconditions:** an application is pending

**Main path**
1. The administrator opens **Restaurants** or **Riders** and filters to **Awaiting approval**.
2. They click **Approve**.
3. `AdminService` sets the status and notifies the manager or rider.

**Alternatives**
- *Reject a restaurant* — a confirmation is required; the restaurant is hidden and closed.
- *Suspend a rider* — a confirmation is required; the rider is taken offline immediately.

**Postconditions:** an approved restaurant is visible to customers; an approved rider can go
online.

---

## UC-17 Manage coupons

**Actor:** administrator

**Main path**
1. The administrator opens **Coupons** and clicks **Create coupon**.
2. They choose a type; only the fields that type needs are shown.
3. `CouponService` validates the combination and stores the coupon.
4. They can later edit it, or deactivate it.

**Alternatives**
- *A duplicate code* — refused.
- *A percentage outside 1–90, or a non-positive fixed amount* — refused.
- *Deactivating* — a confirmation explains it stops applying at checkout at once.

**Postconditions:** an active coupon can be used by customers immediately; a deactivated one
cannot.

---

## UC-18 Reset the demo data

**Actor:** administrator

**Main path**
1. The administrator clicks **Reset demo data** on the dashboard.
2. A confirmation explains that everything created during the session is discarded.
3. `AdminService` discards every live cart, then `DemoDataResetter` clears the store, rewinds
   the id sequences, and reloads the original dataset.

**Alternatives**
- *Cancelled* — nothing changes.

**Postconditions:** every dashboard shows exactly the data it showed at startup, and the demo
can be run again without restarting the application.
