package com.foodexpress.repository.inmemory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.foodexpress.data.DemoDataStore;
import com.foodexpress.model.Review;
import com.foodexpress.model.enums.ReviewTarget;
import com.foodexpress.repository.ReviewRepository;

import javafx.collections.ObservableList;

/** In-memory review storage backed by {@link DemoDataStore}. */
public class InMemoryReviewRepository extends AbstractInMemoryRepository<Review>
        implements ReviewRepository {

    private static final Comparator<Review> NEWEST_FIRST =
            Comparator.comparing(Review::getCreatedAt).reversed();

    private final DemoDataStore store;

    public InMemoryReviewRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    protected Map<Long, Review> entities() {
        return store.reviews();
    }

    @Override
    protected ObservableList<Review> entityList() {
        return store.reviewList();
    }

    @Override
    protected long idOf(Review review) {
        return review.getId();
    }

    @Override
    public List<Review> findByRestaurantId(long restaurantId) {
        return filterSorted(review -> review.getTarget() == ReviewTarget.RESTAURANT
                && review.getTargetId() == restaurantId, NEWEST_FIRST);
    }

    @Override
    public List<Review> findByRiderId(long riderId) {
        return filterSorted(review -> review.getTarget() == ReviewTarget.RIDER
                && review.getTargetId() == riderId, NEWEST_FIRST);
    }

    @Override
    public List<Review> findByOrderId(long orderId) {
        return filter(review -> review.getOrderId() == orderId);
    }

    @Override
    public List<Review> findByCustomerId(long customerId) {
        return filterSorted(review -> review.getCustomerId() == customerId, NEWEST_FIRST);
    }

    @Override
    public boolean existsForOrderAndTarget(long orderId, ReviewTarget target) {
        return stream().anyMatch(
                review -> review.getOrderId() == orderId && review.getTarget() == target);
    }

    @Override
    public ObservableList<Review> observableReviews() {
        return store.reviewView();
    }
}
