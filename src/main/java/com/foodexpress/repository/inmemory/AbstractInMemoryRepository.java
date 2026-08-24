package com.foodexpress.repository.inmemory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

import javafx.collections.ObservableList;

/**
 * Shared behaviour of every in-memory repository.
 *
 * <p>Each entity family is stored twice: a {@code Map<Long, T>} for identity lookup and an
 * {@link ObservableList} the UI observes. Keeping the code that writes both in one place is
 * what guarantees they stay consistent.</p>
 *
 * <p>No method here ever returns the live map or list; callers get snapshots or unmodifiable
 * views.</p>
 */
abstract class AbstractInMemoryRepository<T> {

    /** The identity map held by the demo data store. */
    protected abstract Map<Long, T> entities();

    /** The observable mirror held by the demo data store. */
    protected abstract ObservableList<T> entityList();

    /** Reads the id of an entity, so this class can index it without reflection. */
    protected abstract long idOf(T entity);

    public T save(T entity) {
        T previous = entities().put(idOf(entity), entity);
        if (previous == null) {
            entityList().add(entity);
            return entity;
        }
        int index = entityList().indexOf(previous);
        if (index >= 0) {
            entityList().set(index, entity);
        } else {
            entityList().add(entity);
        }
        return entity;
    }

    public Optional<T> findById(long id) {
        return Optional.ofNullable(entities().get(id));
    }

    public List<T> findAll() {
        return List.copyOf(entities().values());
    }

    public boolean deleteById(long id) {
        T removed = entities().remove(id);
        if (removed == null) {
            return false;
        }
        entityList().remove(removed);
        return true;
    }

    public long count() {
        return entities().size();
    }

    public void clear() {
        entities().clear();
        entityList().clear();
    }

    // --- query helpers used by the concrete repositories ----------------------

    protected Stream<T> stream() {
        return entities().values().stream();
    }

    protected List<T> filter(Predicate<T> predicate) {
        return stream().filter(predicate).toList();
    }

    protected List<T> filterSorted(Predicate<T> predicate, Comparator<T> comparator) {
        return stream().filter(predicate).sorted(comparator).toList();
    }
}
