package com.foodexpress.repository;

import java.util.List;
import java.util.Optional;

/**
 * Storage contract shared by every FoodExpress repository.
 *
 * <p>Services depend on this interface and never on the in-memory implementation, so the fact
 * that the demo keeps everything in a {@code Map} does not leak into business code.</p>
 *
 * <p>Implementations must never hand out a mutable reference to their internal collections:
 * {@link #findAll()} and every other multi-result method returns a snapshot or an unmodifiable
 * view.</p>
 */
public interface CrudRepository<T> {

    /** Inserts the entity, or replaces the one already stored under the same id. */
    T save(T entity);

    Optional<T> findById(long id);

    /** Unmodifiable snapshot of everything stored. */
    List<T> findAll();

    /** @return {@code true} when an entity was actually removed */
    boolean deleteById(long id);

    long count();

    /** Removes everything; used by the demo-data reset. */
    void clear();

    default boolean existsById(long id) {
        return findById(id).isPresent();
    }
}
