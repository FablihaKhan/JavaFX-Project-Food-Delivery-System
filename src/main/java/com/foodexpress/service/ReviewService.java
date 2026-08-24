package com.foodexpress.service;

import java.util.List;
import java.util.Optional;

import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Review;
import com.foodexpress.model.Rider;
import com.foodexpress.model.enums.NotificationType;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.ReviewTarget;
import com.foodexpress.repository.OrderRepository;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.repository.ReviewRepository;
import com.foodexpress.repository.RiderRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;
import com.foodexpress.validation.Validators;

/**
 * Reviews of restaurants and riders.
 *
 * <p>Three rules are enforced here and nowhere else: only a delivered order can be reviewed,
 * only by the customer who placed it, and only once per target. A rider review additionally
 * requires that a rider actually carried the order.</p>
 */
public class ReviewService {

    private final ReviewRepository reviews;
    private final OrderRepository orders;
    private final RestaurantRepository restaurants;
    private final RiderRepository riders;
    private final NotificationService notificationService;
    private final IdGenerator ids;

    public ReviewService(ReviewRepository reviews, OrderRepository orders,
                         RestaurantRepository restaurants, RiderRepository riders,
                         NotificationService notificationService, IdGenerator ids) {
        this.reviews = reviews;
        this.orders = orders;
        this.restaurants = restaurants;
        this.riders = riders;
        this.notificationService = notificationService;
        this.ids = ids;
    }

    // =========================================================================
    // Writing
    // =========================================================================

    /**
     * Reviews the restaurant that cooked a delivered order.
     *
     * @throws BusinessRuleException if the order is not delivered, is not the reviewer's, or
     *         has already been reviewed
     */
    public Review reviewRestaurant(long orderId, long customerId, int rating, String comment) {
        Order order = requireReviewable(orderId, customerId, ReviewTarget.RESTAURANT);
        int stars = Validators.requireRating(rating);

        Review review = new Review(ids.next(Sequence.REVIEW), order.getId(),
                order.getOrderNumber(), customerId, order.getCustomerName(),
                ReviewTarget.RESTAURANT, order.getRestaurantId(), stars, comment);
        reviews.save(review);

        // Fold the new score into the restaurant's running average.
        restaurants.findById(order.getRestaurantId()).ifPresent(restaurant -> {
            restaurant.registerRating(stars);
            restaurants.save(restaurant);
            notificationService.notifyRestaurant(order, NotificationType.SYSTEM,
                    "New review received",
                    order.getCustomerName() + " left a " + stars + "-star review on order "
                            + order.getOrderNumber() + ".");
        });

        return review;
    }

    /** Reviews the rider who delivered an order. */
    public Review reviewRider(long orderId, long customerId, int rating, String comment) {
        Order order = requireReviewable(orderId, customerId, ReviewTarget.RIDER);
        int stars = Validators.requireRating(rating);

        if (!order.hasRider()) {
            throw new BusinessRuleException(
                    "No rider was assigned to this order, so there is nobody to review.");
        }

        Review review = new Review(ids.next(Sequence.REVIEW), order.getId(),
                order.getOrderNumber(), customerId, order.getCustomerName(),
                ReviewTarget.RIDER, order.getRiderId(), stars, comment);
        reviews.save(review);

        riders.findById(order.getRiderId()).ifPresent(rider -> {
            rider.registerRating(stars);
            riders.save(rider);
            notificationService.notifyRider(order, NotificationType.SYSTEM, "New rider review",
                    "You received a " + stars + "-star review for order "
                            + order.getOrderNumber() + ".");
        });

        return review;
    }

    /**
     * The single place the review rules live.
     *
     * @return the order, once it is established that this customer may review it
     */
    private Order requireReviewable(long orderId, long customerId, ReviewTarget target) {
        Order order = orders.findById(orderId).orElseThrow(
                () -> new NotFoundException("That order could not be found."));

        if (order.getCustomerId() != customerId) {
            throw new BusinessRuleException("You can only review your own orders.");
        }
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new BusinessRuleException(
                    "Only delivered orders can be reviewed. This one is "
                            + order.getStatus().getLabel().toLowerCase() + ".");
        }
        if (reviews.existsForOrderAndTarget(orderId, target)) {
            throw new BusinessRuleException(
                    "You have already left a " + target.getLabel().toLowerCase()
                            + " review for order " + order.getOrderNumber() + ".");
        }
        return order;
    }

    // =========================================================================
    // Reading
    // =========================================================================

    /** Whether this customer may still leave a review of that kind for the order. */
    public boolean canReview(Order order, long customerId, ReviewTarget target) {
        if (order.getCustomerId() != customerId
                || order.getStatus() != OrderStatus.DELIVERED
                || reviews.existsForOrderAndTarget(order.getId(), target)) {
            return false;
        }
        return target != ReviewTarget.RIDER || order.hasRider();
    }

    public List<Review> reviewsOfRestaurant(long restaurantId) {
        return reviews.findByRestaurantId(restaurantId);
    }

    public List<Review> reviewsOfRider(long riderId) {
        return reviews.findByRiderId(riderId);
    }

    public List<Review> reviewsByCustomer(long customerId) {
        return reviews.findByCustomerId(customerId);
    }

    public List<Review> reviewsForOrder(long orderId) {
        return reviews.findByOrderId(orderId);
    }

    public Optional<Review> findForOrder(long orderId, ReviewTarget target) {
        return reviews.findByOrderId(orderId).stream()
                .filter(review -> review.getTarget() == target)
                .findFirst();
    }

    /** Mean score for a restaurant, or 0 when nobody has reviewed it. */
    public double averageRatingOfRestaurant(long restaurantId) {
        List<Review> found = reviewsOfRestaurant(restaurantId);
        return found.isEmpty() ? 0.0
                : Math.round(found.stream().mapToInt(Review::getRating).average().orElse(0) * 10.0)
                / 10.0;
    }

    /** The restaurant a review is about, for the admin's review list. */
    public Optional<Restaurant> restaurantOf(Review review) {
        return review.getTarget() == ReviewTarget.RESTAURANT
                ? restaurants.findById(review.getTargetId())
                : Optional.empty();
    }

    /** The rider a review is about. */
    public Optional<Rider> riderOf(Review review) {
        return review.getTarget() == ReviewTarget.RIDER
                ? riders.findById(review.getTargetId())
                : Optional.empty();
    }
}
