package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import com.foodexpress.TestFixture;
import com.foodexpress.dto.CartTotals;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.Cart;
import com.foodexpress.model.Customer;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.util.MoneyUtil;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("CartService - cart rules and money")
class CartServiceTest {

    private TestFixture fixture;
    private CartService cart;
    private Customer customer;

    private Restaurant biryaniHouse;
    private Restaurant burgerStation;
    private MenuItem kacchi;
    private MenuItem borhani;
    private MenuItem beefBurger;

    @BeforeEach
    void setUp() {
        fixture = TestFixture.loaded();
        RestaurantService restaurantService =
                new RestaurantService(fixture.restaurants, fixture.users);
        MenuService menuService =
                new MenuService(fixture.menus, fixture.restaurants, fixture.ids);
        CouponService couponService = new CouponService(fixture.coupons, fixture.ids);
        cart = new CartService(restaurantService, menuService, couponService);

        customer = (Customer) fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
        biryaniHouse = restaurantByName("Dhaka Biryani House");
        burgerStation = restaurantByName("Burger Station");
        kacchi = itemByName(biryaniHouse, "Kacchi Biryani");
        borhani = itemByName(biryaniHouse, "Borhani");
        beefBurger = itemByName(burgerStation, "Classic Beef Burger");
    }

    private Restaurant restaurantByName(String name) {
        return fixture.restaurants.findAll().stream()
                .filter(r -> r.getName().equals(name)).findFirst().orElseThrow();
    }

    private MenuItem itemByName(Restaurant restaurant, String name) {
        return fixture.menus.findByRestaurantId(restaurant.getId()).stream()
                .filter(item -> item.getName().equals(name)).findFirst().orElseThrow();
    }

    private long id() {
        return customer.getId();
    }

    @Nested
    @DisplayName("adding items")
    class AddingItems {

        @Test
        @DisplayName("adding an item binds the cart to its restaurant")
        void addBindsRestaurant() {
            Cart result = cart.addItem(id(), kacchi.getId(), 2);

            assertEquals(1, result.getDistinctItemCount());
            assertEquals(2, result.getTotalQuantity());
            assertEquals(biryaniHouse.getId(), result.getRestaurantId());
            assertEquals(biryaniHouse.getName(), result.getRestaurantName());
        }

        @Test
        @DisplayName("adding the same item twice merges into one line")
        void addMergesLines() {
            cart.addItem(id(), kacchi.getId(), 1);
            Cart result = cart.addItem(id(), kacchi.getId(), 2);

            assertEquals(1, result.getDistinctItemCount());
            assertEquals(3, result.getTotalQuantity());
        }

        @Test
        @DisplayName("an unavailable item cannot be added")
        void unavailableItemIsRefused() {
            kacchi.setAvailable(false);
            fixture.menus.save(kacchi);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> cart.addItem(id(), kacchi.getId(), 1));
            assertTrue(e.getMessage().contains("sold out"), e.getMessage());
            assertTrue(cart.cartOf(id()).isEmpty());
        }

        @Test
        @DisplayName("nothing can be added from a closed restaurant")
        void closedRestaurantIsRefused() {
            biryaniHouse.setOpen(false);
            fixture.restaurants.save(biryaniHouse);

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> cart.addItem(id(), kacchi.getId(), 1));
            assertTrue(e.getMessage().contains("closed"), e.getMessage());
        }

        @Test
        @DisplayName("nothing can be added from an unapproved restaurant")
        void unapprovedRestaurantIsRefused() {
            biryaniHouse.setApprovalStatus(
                    com.foodexpress.model.enums.RestaurantApprovalStatus.PENDING);
            fixture.restaurants.save(biryaniHouse);

            assertThrows(BusinessRuleException.class,
                    () -> cart.addItem(id(), kacchi.getId(), 1));
        }

        @Test
        @DisplayName("an unknown menu item is reported clearly")
        void unknownItem() {
            assertThrows(NotFoundException.class, () -> cart.addItem(id(), 999_999L, 1));
        }
    }

    @Nested
    @DisplayName("the single-restaurant rule")
    class SingleRestaurantRule {

        @Test
        @DisplayName("food from a second restaurant raises a cross-restaurant conflict")
        void crossRestaurantIsRefused() {
            cart.addItem(id(), kacchi.getId(), 1);

            CartService.CrossRestaurantException conflict =
                    assertThrows(CartService.CrossRestaurantException.class,
                            () -> cart.addItem(id(), beefBurger.getId(), 1));

            assertEquals("Dhaka Biryani House", conflict.getCurrentRestaurantName());
            assertEquals("Burger Station", conflict.getNewRestaurantName());
            assertEquals(beefBurger, conflict.getAttemptedItem());
        }

        @Test
        @DisplayName("the refused item is not silently added")
        void refusedItemIsNotAdded() {
            cart.addItem(id(), kacchi.getId(), 1);
            assertThrows(CartService.CrossRestaurantException.class,
                    () -> cart.addItem(id(), beefBurger.getId(), 1));

            Cart current = cart.cartOf(id());
            assertEquals(1, current.getDistinctItemCount());
            assertEquals(biryaniHouse.getId(), current.getRestaurantId());
            assertTrue(current.findItem(beefBurger.getId()).isEmpty());
        }

        @Test
        @DisplayName("clearing first lets the new restaurant's food in")
        void clearAndAddStartsANewCart() {
            cart.addItem(id(), kacchi.getId(), 2);
            Cart result = cart.clearAndAddItem(id(), beefBurger.getId(), 1);

            assertEquals(1, result.getDistinctItemCount());
            assertEquals(burgerStation.getId(), result.getRestaurantId());
            assertTrue(result.findItem(kacchi.getId()).isEmpty());
        }

        @Test
        @DisplayName("more food from the same restaurant is always allowed")
        void sameRestaurantIsFine() {
            cart.addItem(id(), kacchi.getId(), 1);
            Cart result = cart.addItem(id(), borhani.getId(), 2);

            assertEquals(2, result.getDistinctItemCount());
        }

        @Test
        @DisplayName("emptying the cart releases its restaurant binding")
        void emptyingReleasesTheBinding() {
            cart.addItem(id(), kacchi.getId(), 1);
            cart.removeItem(id(), kacchi.getId());

            assertNull(cart.cartOf(id()).getRestaurantId());
            assertEquals(1, cart.addItem(id(), beefBurger.getId(), 1).getDistinctItemCount());
        }
    }

    @Nested
    @DisplayName("quantity")
    class Quantity {

        @Test
        @DisplayName("quantity must be at least 1 when adding")
        void addRejectsZeroOrNegative() {
            assertThrows(ValidationException.class, () -> cart.addItem(id(), kacchi.getId(), 0));
            assertThrows(ValidationException.class, () -> cart.addItem(id(), kacchi.getId(), -2));
        }

        @Test
        @DisplayName("quantity cannot be set below 1")
        void updateRejectsZero() {
            cart.addItem(id(), kacchi.getId(), 2);
            assertThrows(ValidationException.class,
                    () -> cart.updateQuantity(id(), kacchi.getId(), 0));
            assertEquals(2, cart.cartOf(id()).findItem(kacchi.getId()).orElseThrow()
                    .getQuantity());
        }

        @Test
        @DisplayName("increase and decrease step the quantity by one")
        void stepping() {
            cart.addItem(id(), kacchi.getId(), 1);

            cart.increaseQuantity(id(), kacchi.getId());
            assertEquals(2, cart.cartOf(id()).findItem(kacchi.getId()).orElseThrow()
                    .getQuantity());

            cart.decreaseQuantity(id(), kacchi.getId());
            assertEquals(1, cart.cartOf(id()).findItem(kacchi.getId()).orElseThrow()
                    .getQuantity());
        }

        @Test
        @DisplayName("decreasing past one removes the line, as a minus button should")
        void decreasingPastOneRemovesTheLine() {
            cart.addItem(id(), kacchi.getId(), 1);
            cart.decreaseQuantity(id(), kacchi.getId());

            assertTrue(cart.cartOf(id()).isEmpty());
        }

        @Test
        @DisplayName("changing the quantity of a missing line is reported")
        void missingLine() {
            assertThrows(BusinessRuleException.class,
                    () -> cart.updateQuantity(id(), kacchi.getId(), 2));
        }
    }

    @Nested
    @DisplayName("totals")
    class Totals {

        @Test
        @DisplayName("an empty cart has zero everywhere")
        void emptyCart() {
            CartTotals totals = cart.totalsFor(id());

            assertTrue(totals.isEmpty());
            assertEquals(MoneyUtil.ZERO, totals.subtotal());
            assertEquals(MoneyUtil.ZERO, totals.grandTotal());
        }

        @Test
        @DisplayName("the subtotal is the sum of unit price times quantity")
        void subtotal() {
            cart.addItem(id(), kacchi.getId(), 2);   // 420.00 x 2 = 840.00
            cart.addItem(id(), borhani.getId(), 3);  //  70.00 x 3 = 210.00

            assertEquals(MoneyUtil.of("1050.00"), cart.totalsFor(id()).subtotal());
        }

        @Test
        @DisplayName("the grand total is subtotal minus discount plus delivery plus service")
        void grandTotalComposition() {
            cart.addItem(id(), kacchi.getId(), 1);   // 420.00
            CartTotals totals = cart.totalsFor(id());

            BigDecimal expected = MoneyUtil.add(
                    MoneyUtil.add(
                            MoneyUtil.subtract(totals.subtotal(), totals.discount()),
                            totals.deliveryFee()),
                    totals.serviceFee());

            assertEquals(expected, totals.grandTotal());
        }

        @Test
        @DisplayName("the delivery fee comes from the restaurant")
        void deliveryFeeFromRestaurant() {
            cart.addItem(id(), kacchi.getId(), 1);

            assertEquals(biryaniHouse.getDeliveryFee(), cart.totalsFor(id()).deliveryFee());
        }

        @Test
        @DisplayName("the service fee is 5% of the subtotal, capped at BDT 30")
        void serviceFeeIsCapped() {
            cart.addItem(id(), borhani.getId(), 1); // 70.00 -> 5% = 3.50
            assertEquals(MoneyUtil.of("3.50"), cart.totalsFor(id()).serviceFee());

            cart.addItem(id(), kacchi.getId(), 3);  // subtotal 1330.00 -> 5% = 66.50, capped
            assertEquals(MoneyUtil.of("30.00"), cart.totalsFor(id()).serviceFee());
        }

        @Test
        @DisplayName("every money figure carries the two-decimal money scale")
        void moneyScale() {
            cart.addItem(id(), kacchi.getId(), 3);
            CartTotals totals = cart.totalsFor(id());

            assertEquals(2, totals.subtotal().scale());
            assertEquals(2, totals.discount().scale());
            assertEquals(2, totals.deliveryFee().scale());
            assertEquals(2, totals.serviceFee().scale());
            assertEquals(2, totals.grandTotal().scale());
        }

        @Test
        @DisplayName("totals follow every quantity change")
        void totalsTrackChanges() {
            cart.addItem(id(), kacchi.getId(), 1);
            BigDecimal one = cart.totalsFor(id()).subtotal();

            cart.increaseQuantity(id(), kacchi.getId());
            BigDecimal two = cart.totalsFor(id()).subtotal();

            assertEquals(MoneyUtil.multiply(one, 2), two);
        }
    }

    @Nested
    @DisplayName("coupons")
    class Coupons {

        @Test
        @DisplayName("WELCOME20 takes 20% off, capped at BDT 150")
        void percentageCouponIsCapped() {
            cart.addItem(id(), kacchi.getId(), 1);   // 420.00 -> 20% = 84.00, under the cap
            cart.applyCoupon(id(), "WELCOME20");
            assertEquals(MoneyUtil.of("84.00"), cart.totalsFor(id()).discount());

            cart.updateQuantity(id(), kacchi.getId(), 5); // 2100.00 -> 20% = 420.00, capped
            assertEquals(MoneyUtil.of("150.00"), cart.totalsFor(id()).discount());
        }

        @Test
        @DisplayName("SAVE100 needs a subtotal of at least BDT 500")
        void minimumOrderIsEnforced() {
            cart.addItem(id(), borhani.getId(), 1);  // 70.00
            var rejected = cart.applyCoupon(id(), "SAVE100");

            assertFalse(rejected.accepted());
            assertTrue(rejected.message().contains("500"), rejected.message());
            assertEquals(MoneyUtil.ZERO, cart.totalsFor(id()).discount());

            cart.addItem(id(), kacchi.getId(), 2);   // subtotal now 910.00
            var accepted = cart.applyCoupon(id(), "SAVE100");

            assertTrue(accepted.accepted());
            assertEquals(MoneyUtil.of("100.00"), cart.totalsFor(id()).discount());
        }

        @Test
        @DisplayName("FREEDEL removes the delivery fee")
        void freeDeliveryCoupon() {
            cart.addItem(id(), kacchi.getId(), 1);
            assertTrue(MoneyUtil.isPositive(cart.totalsFor(id()).deliveryFee()));

            cart.applyCoupon(id(), "FREEDEL");
            CartTotals totals = cart.totalsFor(id());

            assertEquals(MoneyUtil.ZERO, totals.deliveryFee());
            assertTrue(totals.isDeliveryFree());
        }

        @Test
        @DisplayName("an unknown or inactive code is refused with a reason")
        void badCodes() {
            cart.addItem(id(), kacchi.getId(), 2);

            var unknown = cart.applyCoupon(id(), "NOPE123");
            assertFalse(unknown.accepted());
            assertNotNull(unknown.message());

            var inactive = cart.applyCoupon(id(), "EIDFEAST");
            assertFalse(inactive.accepted());
            assertTrue(inactive.message().contains("not active"), inactive.message());
        }

        @Test
        @DisplayName("a coupon is dropped when the cart stops qualifying for it")
        void couponDropsWhenCartNoLongerQualifies() {
            cart.addItem(id(), kacchi.getId(), 2);   // 840.00
            assertTrue(cart.applyCoupon(id(), "SAVE100").accepted());
            assertEquals(MoneyUtil.of("100.00"), cart.totalsFor(id()).discount());

            cart.updateQuantity(id(), kacchi.getId(), 1); // 420.00, below the minimum

            CartTotals totals = cart.totalsFor(id());
            assertEquals(MoneyUtil.ZERO, totals.discount(),
                    "a coupon that no longer qualifies must stop discounting");
            assertFalse(cart.cartOf(id()).hasCoupon());
        }

        @Test
        @DisplayName("removing the coupon restores the full price")
        void removingACoupon() {
            cart.addItem(id(), kacchi.getId(), 1);
            BigDecimal fullPrice = cart.totalsFor(id()).grandTotal();

            cart.applyCoupon(id(), "WELCOME20");
            assertTrue(cart.totalsFor(id()).grandTotal().compareTo(fullPrice) < 0);

            cart.removeCoupon(id());
            assertEquals(fullPrice, cart.totalsFor(id()).grandTotal());
        }

        @Test
        @DisplayName("a discount never exceeds the value of the food")
        void discountNeverExceedsSubtotal() {
            cart.addItem(id(), borhani.getId(), 1);  // 70.00
            fixture.coupons.findByCode("SAVE100").ifPresent(coupon -> {
                coupon.setMinimumOrder(MoneyUtil.ZERO);
                fixture.coupons.save(coupon);
            });

            cart.applyCoupon(id(), "SAVE100");
            CartTotals totals = cart.totalsFor(id());

            assertEquals(MoneyUtil.of("70.00"), totals.discount());
            assertTrue(MoneyUtil.isPositive(totals.grandTotal())
                    || MoneyUtil.isZero(totals.grandTotal()));
        }
    }

    @Nested
    @DisplayName("minimum order and isolation")
    class MinimumOrderAndIsolation {

        @Test
        @DisplayName("a cart below the restaurant minimum reports the shortfall")
        void shortfallIsReported() {
            cart.addItem(id(), borhani.getId(), 1); // 70.00, minimum is 250.00

            String shortfall = cart.minimumOrderShortfall(id());
            assertNotNull(shortfall);
            assertTrue(shortfall.contains("180.00"), shortfall);

            cart.addItem(id(), kacchi.getId(), 1);  // now 490.00
            assertNull(cart.minimumOrderShortfall(id()));
        }

        @Test
        @DisplayName("each customer has their own cart")
        void cartsAreIsolated() {
            Customer other = (Customer) fixture.users
                    .findByEmail("rafid@foodexpress.com").orElseThrow();

            cart.addItem(id(), kacchi.getId(), 2);
            cart.addItem(other.getId(), beefBurger.getId(), 1);

            assertEquals(2, cart.cartOf(id()).getTotalQuantity());
            assertEquals(1, cart.cartOf(other.getId()).getTotalQuantity());
            assertEquals(biryaniHouse.getId(), cart.cartOf(id()).getRestaurantId());
            assertEquals(burgerStation.getId(), cart.cartOf(other.getId()).getRestaurantId());
        }

        @Test
        @DisplayName("special instructions attach to a single line")
        void specialInstructions() {
            cart.addItem(id(), kacchi.getId(), 1);
            cart.addItem(id(), borhani.getId(), 1);
            cart.setSpecialInstructions(id(), kacchi.getId(), "  Extra potato  ");

            assertEquals("Extra potato",
                    cart.cartOf(id()).findItem(kacchi.getId()).orElseThrow()
                            .getSpecialInstructions());
            assertFalse(cart.cartOf(id()).findItem(borhani.getId()).orElseThrow()
                    .hasSpecialInstructions());
        }

        @Test
        @DisplayName("clearing empties the cart and its coupon")
        void clearing() {
            cart.addItem(id(), kacchi.getId(), 2);
            cart.applyCoupon(id(), "WELCOME20");

            cart.clear(id());

            assertTrue(cart.cartOf(id()).isEmpty());
            assertFalse(cart.cartOf(id()).hasCoupon());
            assertNull(cart.cartOf(id()).getRestaurantId());
        }
    }
}
