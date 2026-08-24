package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodexpress.ServiceFixture;
import com.foodexpress.dto.PlaceOrderRequest;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Review;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.PaymentMethod;
import com.foodexpress.model.enums.ReviewTarget;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("ReviewService - who may review what")
class ReviewServiceTest {

    private ServiceFixture app;
    private Customer customer;
    private Rider rider;
    private User adminUser;

    @BeforeEach
    void setUp() {
        app = new ServiceFixture();
        customer = app.customer();
        rider = app.rider();
        adminUser = app.admin();
    }

    /** Runs a brand new order all the way to DELIVERED so it can be reviewed. */
    private Order deliveredOrder() {
        Restaurant restaurant = app.biryaniHouse();
        User manager = app.managerOf(restaurant);

        app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
        Order order = app.checkout.placeOrder(customer, PlaceOrderRequest.of(customer.getId(),
                customer.getDefaultAddress().orElseThrow().getId(),
                PaymentMethod.CASH_ON_DELIVERY, null));

        app.orders.accept(order.getId(), manager);
        app.orders.startPreparing(order.getId(), manager);
        app.orders.markReadyForPickup(order.getId(), manager);

        DeliveryAssignment assignment =
                app.riderService.assignRider(order.getId(), rider.getId(), adminUser);
        app.riderService.acceptAssignment(assignment.getId(), rider);
        app.riderService.markPickedUp(order.getId(), rider);
        app.riderService.markOnTheWay(order.getId(), rider);
        app.riderService.markDelivered(order.getId(), rider);

        return order;
    }

    @Nested
    @DisplayName("eligibility")
    class Eligibility {

        @Test
        @DisplayName("a delivered order can be reviewed by its own customer")
        void deliveredOrderIsReviewable() {
            Order order = deliveredOrder();

            assertTrue(app.reviews.canReview(order, customer.getId(),
                    ReviewTarget.RESTAURANT));
            assertTrue(app.reviews.canReview(order, customer.getId(), ReviewTarget.RIDER));
        }

        @Test
        @DisplayName("an order that is not delivered cannot be reviewed")
        void undeliveredOrderCannotBeReviewed() {
            app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
            Order placed = app.checkout.placeOrder(customer, PlaceOrderRequest.of(
                    customer.getId(), customer.getDefaultAddress().orElseThrow().getId(),
                    PaymentMethod.CASH_ON_DELIVERY, null));

            assertFalse(app.reviews.canReview(placed, customer.getId(),
                    ReviewTarget.RESTAURANT));

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.reviews.reviewRestaurant(placed.getId(), customer.getId(), 5, ""));
            assertTrue(e.getMessage().contains("Only delivered orders"), e.getMessage());
        }

        @Test
        @DisplayName("a cancelled order cannot be reviewed")
        void cancelledOrderCannotBeReviewed() {
            app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
            Order order = app.checkout.placeOrder(customer, PlaceOrderRequest.of(
                    customer.getId(), customer.getDefaultAddress().orElseThrow().getId(),
                    PaymentMethod.CASH_ON_DELIVERY, null));
            app.orders.cancel(order.getId(), customer, "Changed my mind");

            assertThrows(BusinessRuleException.class,
                    () -> app.reviews.reviewRestaurant(order.getId(), customer.getId(), 5, ""));
        }

        @Test
        @DisplayName("only the order's own customer may review it")
        void onlyTheOrdersCustomer() {
            Order order = deliveredOrder();
            Customer other = app.customer("rafid@foodexpress.com");

            assertFalse(app.reviews.canReview(order, other.getId(), ReviewTarget.RESTAURANT));

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.reviews.reviewRestaurant(order.getId(), other.getId(), 5, ""));
            assertTrue(e.getMessage().contains("your own orders"), e.getMessage());
        }

        @Test
        @DisplayName("an order with no rider cannot receive a rider review")
        void noRiderMeansNoRiderReview() {
            // A seeded delivered order always has a rider, so build one that never got past
            // the restaurant and force it to DELIVERED is impossible; instead check the guard
            // directly on an order that has no rider.
            app.carts.addItem(customer.getId(), app.kacchi().getId(), 2);
            Order order = app.checkout.placeOrder(customer, PlaceOrderRequest.of(
                    customer.getId(), customer.getDefaultAddress().orElseThrow().getId(),
                    PaymentMethod.CASH_ON_DELIVERY, null));

            assertFalse(order.hasRider());
            assertFalse(app.reviews.canReview(order, customer.getId(), ReviewTarget.RIDER));
        }

        @Test
        @DisplayName("an unknown order is reported clearly")
        void unknownOrder() {
            assertThrows(NotFoundException.class,
                    () -> app.reviews.reviewRestaurant(999_999L, customer.getId(), 5, ""));
        }
    }

    @Nested
    @DisplayName("one review per target")
    class OneEach {

        @Test
        @DisplayName("a restaurant review can be left exactly once")
        void restaurantReviewIsOnce() {
            Order order = deliveredOrder();

            app.reviews.reviewRestaurant(order.getId(), customer.getId(), 5, "Excellent");

            assertFalse(app.reviews.canReview(order, customer.getId(),
                    ReviewTarget.RESTAURANT));

            BusinessRuleException e = assertThrows(BusinessRuleException.class,
                    () -> app.reviews.reviewRestaurant(order.getId(), customer.getId(), 3, ""));
            assertTrue(e.getMessage().contains("already left"), e.getMessage());
        }

        @Test
        @DisplayName("a rider review can be left exactly once")
        void riderReviewIsOnce() {
            Order order = deliveredOrder();

            app.reviews.reviewRider(order.getId(), customer.getId(), 4, "Quick");

            assertThrows(BusinessRuleException.class,
                    () -> app.reviews.reviewRider(order.getId(), customer.getId(), 5, ""));
        }

        @Test
        @DisplayName("the restaurant and rider reviews are independent of each other")
        void bothTargetsAreSeparate() {
            Order order = deliveredOrder();

            app.reviews.reviewRestaurant(order.getId(), customer.getId(), 5, "Great food");
            assertTrue(app.reviews.canReview(order, customer.getId(), ReviewTarget.RIDER),
                    "reviewing the restaurant must not consume the rider review");

            app.reviews.reviewRider(order.getId(), customer.getId(), 4, "Quick delivery");
            assertEquals(2, app.reviews.reviewsForOrder(order.getId()).size());
        }
    }

    @Nested
    @DisplayName("what a review does")
    class Effects {

        @Test
        @DisplayName("a restaurant review updates the restaurant's rating")
        void restaurantRatingIsUpdated() {
            Restaurant restaurant = app.biryaniHouse();
            int countBefore = restaurant.getRatingCount();
            Order order = deliveredOrder();

            app.reviews.reviewRestaurant(order.getId(), customer.getId(), 5, "Excellent");

            assertEquals(countBefore + 1, restaurant.getRatingCount());
        }

        @Test
        @DisplayName("a rider review updates the rider's rating")
        void riderRatingIsUpdated() {
            int countBefore = rider.getRatingCount();
            Order order = deliveredOrder();

            app.reviews.reviewRider(order.getId(), customer.getId(), 5, "Very fast");

            assertEquals(countBefore + 1, rider.getRatingCount());
        }

        @Test
        @DisplayName("the review appears on the restaurant's review list")
        void reviewIsListed() {
            Restaurant restaurant = app.biryaniHouse();
            int before = app.reviews.reviewsOfRestaurant(restaurant.getId()).size();
            Order order = deliveredOrder();

            Review review = app.reviews.reviewRestaurant(order.getId(), customer.getId(),
                    5, "Excellent");

            assertEquals(before + 1, app.reviews.reviewsOfRestaurant(restaurant.getId()).size());
            assertTrue(app.reviews.reviewsOfRestaurant(restaurant.getId()).contains(review));
            assertEquals(order.getOrderNumber(), review.getOrderNumber());
        }

        @Test
        @DisplayName("the restaurant manager is told about a new review")
        void managerIsNotified() {
            Restaurant restaurant = app.biryaniHouse();
            Order order = deliveredOrder();
            long before = app.notifications.unreadCount(restaurant.getManagerId());

            app.reviews.reviewRestaurant(order.getId(), customer.getId(), 5, "Excellent");

            assertTrue(app.notifications.unreadCount(restaurant.getManagerId()) > before);
        }

        @Test
        @DisplayName("the star rendering matches the score")
        void starRendering() {
            Order order = deliveredOrder();
            Review review = app.reviews.reviewRestaurant(order.getId(), customer.getId(),
                    4, "Good");

            assertEquals("★★★★☆", review.getStars());
        }
    }

    @Nested
    @DisplayName("validation")
    class Validation {

        @Test
        @DisplayName("a rating outside 1 to 5 is rejected")
        void ratingBounds() {
            Order order = deliveredOrder();

            assertThrows(ValidationException.class,
                    () -> app.reviews.reviewRestaurant(order.getId(), customer.getId(), 0, ""));
            assertThrows(ValidationException.class,
                    () -> app.reviews.reviewRestaurant(order.getId(), customer.getId(), 6, ""));
        }

        @Test
        @DisplayName("a rejected review leaves nothing behind")
        void rejectedReviewLeavesNothing() {
            Order order = deliveredOrder();
            long before = app.data.reviews.count();

            assertThrows(ValidationException.class,
                    () -> app.reviews.reviewRestaurant(order.getId(), customer.getId(), 9, ""));

            assertEquals(before, app.data.reviews.count());
            assertTrue(app.reviews.canReview(order, customer.getId(),
                    ReviewTarget.RESTAURANT));
        }

        @Test
        @DisplayName("a comment is optional")
        void commentIsOptional() {
            Order order = deliveredOrder();
            Review review = app.reviews.reviewRestaurant(order.getId(), customer.getId(),
                    5, null);

            assertFalse(review.hasComment());
        }
    }

    @Nested
    @DisplayName("the seeded reviews")
    class SeededReviews {

        @Test
        @DisplayName("every seeded review is on a delivered order by its own customer")
        void seededReviewsAreValid() {
            app.data.reviews.findAll().forEach(review -> {
                Order order = app.orders.require(review.getOrderId());
                assertEquals(OrderStatus.DELIVERED, order.getStatus());
                assertEquals(order.getCustomerId(), review.getCustomerId());
            });
        }

        @Test
        @DisplayName("a seeded delivered order cannot be reviewed twice")
        void seededOrderCannotBeReviewedAgain() {
            Review existing = app.data.reviews.findAll().stream()
                    .filter(review -> review.getTarget() == ReviewTarget.RESTAURANT)
                    .findFirst().orElseThrow();
            Order order = app.orders.require(existing.getOrderId());

            assertThrows(BusinessRuleException.class,
                    () -> app.reviews.reviewRestaurant(order.getId(), order.getCustomerId(),
                            5, "Trying again"));
        }
    }
}
