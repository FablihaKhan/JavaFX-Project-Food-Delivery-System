package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import com.foodexpress.ServiceFixture;
import com.foodexpress.dto.PlaceOrderRequest;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Order;
import com.foodexpress.model.OrderItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.PaymentStatus;
import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("CheckoutService - turning a cart into an order")
class CheckoutServiceTest {

    private ServiceFixture app;
    private Customer customer;
    private Restaurant biryaniHouse;
    private MenuItem kacchi;
    private MenuItem borhani;
    private long addressId;

    @BeforeEach
    void setUp() {
        app = new ServiceFixture();
        customer = app.customer();
        biryaniHouse = app.biryaniHouse();
        kacchi = app.kacchi();
        borhani = app.borhani();
        addressId = customer.getDefaultAddress().orElseThrow().getId();
    }

    private PlaceOrderRequest request(PaymentMethod method) {
        return PlaceOrderRequest.of(customer.getId(), addressId, method, null);
    }

    private Order placeSimpleOrder() {
        app.carts.addItem(customer.getId(), kacchi.getId(), 2);
        app.carts.addItem(customer.getId(), borhani.getId(), 1);
        return app.checkout.placeOrder(customer, request(PaymentMethod.CASH_ON_DELIVERY));
    }

    @Nested
    @DisplayName("a successful order")
    class SuccessfulPlacement {

        @Test
        @DisplayName("the order is stored with a unique number and starts at PLACED")
        void orderIsCreated() {
            long before = app.data.orders.count();
            Order order = placeSimpleOrder();

            assertEquals(before + 1, app.data.orders.count());
            assertEquals(OrderStatus.PLACED, order.getStatus());
            assertNotNull(order.getOrderNumber());
            assertTrue(order.getOrderNumber().startsWith("FE-"));
            assertTrue(app.data.orders.findByOrderNumber(order.getOrderNumber()).isPresent());
        }

        @Test
        @DisplayName("order numbers never repeat within a run")
        void orderNumbersAreUnique() {
            placeSimpleOrder();
            app.carts.addItem(customer.getId(), kacchi.getId(), 1);
            app.checkout.placeOrder(customer, request(PaymentMethod.CASH_ON_DELIVERY));

            long distinct = app.data.orders.findAll().stream()
                    .map(Order::getOrderNumber).distinct().count();
            assertEquals(app.data.orders.count(), distinct);
        }

        @Test
        @DisplayName("the cart is emptied once the order is placed")
        void cartIsCleared() {
            placeSimpleOrder();

            assertTrue(app.carts.cartOf(customer.getId()).isEmpty());
            assertFalse(app.carts.cartOf(customer.getId()).hasCoupon());
        }

        @Test
        @DisplayName("a PLACED history entry is recorded")
        void historyStartsAtPlaced() {
            Order order = placeSimpleOrder();

            assertEquals(1, order.getStatusHistory().size());
            assertEquals(OrderStatus.PLACED, order.getStatusHistory().get(0).getStatus());
            assertEquals(customer.getId(),
                    order.getStatusHistory().get(0).getChangedByUserId());
        }

        @Test
        @DisplayName("the delivery address is copied onto the order")
        void addressIsSnapshotted() {
            var address = customer.getDefaultAddress().orElseThrow();
            Order order = placeSimpleOrder();

            assertEquals(address.getLabel(), order.getDeliveryAddressLabel());
            assertEquals(address.getFullAddress(), order.getDeliveryAddress());
            assertEquals(address.getPhone(), order.getDeliveryPhone());
        }

        @Test
        @DisplayName("an estimated delivery time is set")
        void estimatedTimeIsSet() {
            Order order = placeSimpleOrder();

            assertNotNull(order.getEstimatedDeliveryAt());
            assertTrue(order.getEstimatedDeliveryAt().isAfter(order.getPlacedAt()));
        }

        @Test
        @DisplayName("the customer and the restaurant are both notified")
        void bothPartiesAreNotified() {
            long customerBefore = app.notifications.unreadCount(customer.getId());
            long managerBefore = app.notifications.unreadCount(biryaniHouse.getManagerId());

            placeSimpleOrder();

            assertTrue(app.notifications.unreadCount(customer.getId()) > customerBefore);
            assertTrue(app.notifications.unreadCount(biryaniHouse.getManagerId()) > managerBefore);
        }

        @Test
        @DisplayName("the order is visible to the restaurant immediately")
        void visibleToTheRestaurantAtOnce() {
            Order order = placeSimpleOrder();

            assertTrue(app.orders.incomingOrders(biryaniHouse.getId()).contains(order),
                    "a customer's new order must appear in the restaurant dashboard at once");
            assertTrue(app.orders.allOrders().contains(order),
                    "and in the admin's order monitor");
        }
    }

    @Nested
    @DisplayName("immutable item snapshots")
    class Snapshots {

        @Test
        @DisplayName("item name and price are copied at placement")
        void itemsAreCopied() {
            Order order = placeSimpleOrder();
            OrderItem line = order.getItems().stream()
                    .filter(item -> item.getMenuItemId() == kacchi.getId())
                    .findFirst().orElseThrow();

            assertEquals(kacchi.getName(), line.getItemName());
            assertEquals(kacchi.getPrice(), line.getUnitPrice());
            assertEquals(2, line.getQuantity());
        }

        @Test
        @DisplayName("renaming or repricing the dish afterwards does not change the order")
        void laterMenuEditsDoNotRewriteHistory() {
            Order order = placeSimpleOrder();
            OrderItem line = order.getItems().get(0);
            String originalName = line.getItemName();
            BigDecimal originalPrice = line.getUnitPrice();
            BigDecimal originalTotal = order.getGrandTotal();

            app.menus.updateItem(biryaniHouse.getId(), line.getMenuItemId(),
                    kacchi.getCategoryId(), "Completely Different Dish", "",
                    MoneyUtil.of(9999), "🍛", false, false, true);

            assertEquals(originalName, line.getItemName());
            assertEquals(originalPrice, line.getUnitPrice());
            assertEquals(originalTotal, order.getGrandTotal());
        }

        @Test
        @DisplayName("deleting the dish afterwards does not break the order")
        void deletingTheDishLeavesTheOrderIntact() {
            Order order = placeSimpleOrder();
            OrderItem line = order.getItems().get(0);

            app.menus.removeItem(biryaniHouse.getId(), line.getMenuItemId());

            assertEquals(line.getItemName(),
                    app.orders.require(order.getId()).getItems().get(0).getItemName());
        }

        @Test
        @DisplayName("special instructions travel from the cart onto the order")
        void instructionsAreCarriedOver() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 1);
            app.carts.setSpecialInstructions(customer.getId(), kacchi.getId(), "Extra potato");

            Order order = app.checkout.placeOrder(customer,
                    request(PaymentMethod.CASH_ON_DELIVERY));

            assertEquals("Extra potato", order.getItems().get(0).getSpecialInstructions());
        }

        @Test
        @DisplayName("the order's item list cannot be modified from outside")
        void itemListIsReadOnly() {
            Order order = placeSimpleOrder();
            assertThrows(UnsupportedOperationException.class, () -> order.getItems().clear());
        }
    }

    @Nested
    @DisplayName("money")
    class Money {

        @Test
        @DisplayName("the order total matches what the cart computed")
        void totalsMatchTheCart() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 2);
            app.carts.addItem(customer.getId(), borhani.getId(), 1);
            var totals = app.carts.totalsFor(customer.getId());

            Order order = app.checkout.placeOrder(customer,
                    request(PaymentMethod.CASH_ON_DELIVERY));

            assertEquals(totals.subtotal(), order.getSubtotal());
            assertEquals(totals.deliveryFee(), order.getDeliveryFee());
            assertEquals(totals.serviceFee(), order.getServiceFee());
            assertEquals(totals.grandTotal(), order.getGrandTotal());
        }

        @Test
        @DisplayName("the total equals subtotal minus discount plus delivery plus service")
        void totalIsInternallyConsistent() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 2);
            app.carts.applyCoupon(customer.getId(), "WELCOME20");

            Order order = app.checkout.placeOrder(customer,
                    request(PaymentMethod.CASH_ON_DELIVERY));

            BigDecimal expected = MoneyUtil.add(
                    MoneyUtil.add(
                            MoneyUtil.subtract(order.getSubtotal(), order.getDiscount()),
                            order.getDeliveryFee()),
                    order.getServiceFee());
            assertEquals(expected, order.getGrandTotal());
        }

        @Test
        @DisplayName("an applied coupon is recorded on the order and its usage counted")
        void couponIsRecorded() {
            int usageBefore =
                    app.data.coupons.findByCode("WELCOME20").orElseThrow().getUsageCount();

            app.carts.addItem(customer.getId(), kacchi.getId(), 2);
            app.carts.applyCoupon(customer.getId(), "WELCOME20");
            Order order = app.checkout.placeOrder(customer,
                    request(PaymentMethod.CASH_ON_DELIVERY));

            assertEquals("WELCOME20", order.getAppliedCouponCode());
            assertTrue(MoneyUtil.isPositive(order.getDiscount()));
            assertEquals(usageBefore + 1,
                    app.data.coupons.findByCode("WELCOME20").orElseThrow().getUsageCount());
        }

        @Test
        @DisplayName("a free-delivery coupon zeroes the delivery fee on the order")
        void freeDeliveryCoupon() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 1);
            app.carts.applyCoupon(customer.getId(), "FREEDEL");

            Order order = app.checkout.placeOrder(customer,
                    request(PaymentMethod.CASH_ON_DELIVERY));

            assertEquals(MoneyUtil.ZERO, order.getDeliveryFee());
        }

        @Test
        @DisplayName("every money field on the order carries the money scale")
        void moneyScale() {
            Order order = placeSimpleOrder();

            assertEquals(2, order.getSubtotal().scale());
            assertEquals(2, order.getDiscount().scale());
            assertEquals(2, order.getDeliveryFee().scale());
            assertEquals(2, order.getServiceFee().scale());
            assertEquals(2, order.getGrandTotal().scale());
        }
    }

    @Nested
    @DisplayName("simulated payment")
    class Payment {

        @Test
        @DisplayName("cash on delivery stays PENDING until the food arrives")
        void cashIsPendingAtPlacement() {
            Order order = placeSimpleOrder();

            assertEquals(PaymentMethod.CASH_ON_DELIVERY, order.getPayment().getMethod());
            assertEquals(PaymentStatus.PENDING, order.getPayment().getStatus());
        }

        @Test
        @DisplayName("a simulated card payment settles at checkout")
        void cardSettlesImmediately() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 1);
            Order order = app.checkout.placeOrder(customer,
                    request(PaymentMethod.CARD_SIMULATION));

            assertEquals(PaymentStatus.PAID, order.getPayment().getStatus());
            assertNotNull(order.getPayment().getTransactionReference());
            assertTrue(order.getPayment().getTransactionReference().startsWith("TXN-DEMO-"),
                    "the reference must be visibly a demo value");
        }

        @Test
        @DisplayName("the demo failure option declines the payment and places no order")
        void simulatedFailurePlacesNoOrder() {
            long before = app.data.orders.count();
            app.carts.addItem(customer.getId(), kacchi.getId(), 1);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.checkout.placeOrder(customer, new PlaceOrderRequest(
                            customer.getId(), addressId, PaymentMethod.CARD_SIMULATION,
                            null, true)));

            assertTrue(e.getMessage().contains("declined"), e.getMessage());
            assertEquals(before, app.data.orders.count(), "no order should have been stored");
            assertFalse(app.carts.cartOf(customer.getId()).isEmpty(),
                    "the cart should survive a failed payment");
        }

        @Test
        @DisplayName("the payment amount equals the order total")
        void paymentMatchesTheTotal() {
            Order order = placeSimpleOrder();
            assertEquals(order.getGrandTotal(), order.getPayment().getAmount());
        }
    }

    @Nested
    @DisplayName("checkout is refused when it should be")
    class Refusals {

        @Test
        @DisplayName("an empty cart cannot be checked out")
        void emptyCart() {
            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.checkout.placeOrder(customer,
                            request(PaymentMethod.CASH_ON_DELIVERY)));
            assertTrue(e.getMessage().contains("empty"), e.getMessage());
        }

        @Test
        @DisplayName("an unknown address is refused")
        void unknownAddress() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 2);

            assertThrows(NotFoundException.class, () -> app.checkout.placeOrder(customer,
                    PlaceOrderRequest.of(customer.getId(), 999_999L,
                            PaymentMethod.CASH_ON_DELIVERY, null)));
        }

        @Test
        @DisplayName("another customer's address cannot be used")
        void anotherCustomersAddress() {
            Customer other = app.customer("rafid@foodexpress.com");
            long theirAddress = other.getDefaultAddress().orElseThrow().getId();

            app.carts.addItem(customer.getId(), kacchi.getId(), 2);

            assertThrows(NotFoundException.class, () -> app.checkout.placeOrder(customer,
                    PlaceOrderRequest.of(customer.getId(), theirAddress,
                            PaymentMethod.CASH_ON_DELIVERY, null)));
        }

        @Test
        @DisplayName("a cart below the restaurant minimum is refused")
        void belowMinimumOrder() {
            app.carts.addItem(customer.getId(), borhani.getId(), 1); // 70, minimum 250

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.checkout.placeOrder(customer,
                            request(PaymentMethod.CASH_ON_DELIVERY)));
            assertTrue(e.getMessage().contains("minimum order"), e.getMessage());
        }

        @Test
        @DisplayName("a restaurant that closes mid-checkout blocks the order")
        void restaurantClosedMeanwhile() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 2);

            biryaniHouse.setOpen(false);
            app.data.restaurants.save(biryaniHouse);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.checkout.placeOrder(customer,
                            request(PaymentMethod.CASH_ON_DELIVERY)));
            assertTrue(e.getMessage().contains("closed"), e.getMessage());
        }

        @Test
        @DisplayName("an item that sells out mid-checkout blocks the order")
        void itemSoldOutMeanwhile() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 2);

            kacchi.setAvailable(false);
            app.data.menus.save(kacchi);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.checkout.placeOrder(customer,
                            request(PaymentMethod.CASH_ON_DELIVERY)));
            assertTrue(e.getMessage().contains("sold out"), e.getMessage());
        }

        @Test
        @DisplayName("a coupon that stops qualifying blocks the order rather than silently dropping")
        void couponNoLongerApplicable() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 2);
            app.carts.applyCoupon(customer.getId(), "SAVE100");

            // An admin switches the coupon off between the cart screen and placement.
            var coupon = app.data.coupons.findByCode("SAVE100").orElseThrow();
            coupon.setActive(false);
            app.data.coupons.save(coupon);

            assertThrows(BusinessRuleException.class, () -> app.checkout.placeOrder(customer,
                    request(PaymentMethod.CASH_ON_DELIVERY)));
        }

        @Test
        @DisplayName("no payment method is refused")
        void noPaymentMethod() {
            app.carts.addItem(customer.getId(), kacchi.getId(), 2);

            assertThrows(com.foodexpress.exception.ValidationException.class,
                    () -> app.checkout.placeOrder(customer, PlaceOrderRequest.of(
                            customer.getId(), addressId, null, null)));
        }
    }

    @Nested
    @DisplayName("after placement")
    class AfterPlacement {

        @Test
        @DisplayName("the item's order count grows, feeding the sales summary")
        void popularityIsRecorded() {
            int before = kacchi.getTimesOrdered();
            placeSimpleOrder();

            assertEquals(before + 2,
                    app.data.menus.findById(kacchi.getId()).orElseThrow().getTimesOrdered());
        }

        @Test
        @DisplayName("the order appears in the customer's own history only")
        void historyIsScopedToTheCustomer() {
            Order order = placeSimpleOrder();
            Customer other = app.customer("rafid@foodexpress.com");

            assertTrue(app.orders.historyOf(customer.getId()).contains(order));
            assertFalse(app.orders.historyOf(other.getId()).contains(order));
        }

        @Test
        @DisplayName("a second order starts from a clean cart")
        void secondOrderIsIndependent() {
            Order first = placeSimpleOrder();

            app.carts.addItem(customer.getId(), borhani.getId(), 4); // 280, above the minimum
            Order second = app.checkout.placeOrder(customer,
                    request(PaymentMethod.CASH_ON_DELIVERY));

            assertNotEquals(first.getOrderNumber(), second.getOrderNumber());
            assertEquals(1, second.getDistinctItemCount());
            assertEquals(4, second.getTotalQuantity());
        }
    }
}
