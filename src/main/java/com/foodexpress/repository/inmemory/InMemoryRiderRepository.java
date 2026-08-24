package com.foodexpress.repository.inmemory;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.foodexpress.data.DemoDataStore;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Rider;
import com.foodexpress.repository.RiderRepository;

import javafx.collections.ObservableList;

/**
 * In-memory rider storage backed by {@link DemoDataStore}, including the delivery assignments
 * that link a rider to an order.
 */
public class InMemoryRiderRepository extends AbstractInMemoryRepository<Rider>
        implements RiderRepository {

    private static final Comparator<DeliveryAssignment> NEWEST_ASSIGNMENT_FIRST =
            Comparator.comparing(DeliveryAssignment::getAssignedAt).reversed();

    private final DemoDataStore store;

    public InMemoryRiderRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    protected Map<Long, Rider> entities() {
        return store.riders();
    }

    @Override
    protected ObservableList<Rider> entityList() {
        return store.riderList();
    }

    @Override
    protected long idOf(Rider rider) {
        return rider.getId();
    }

    /** A rider's id is the same as their user id; the profile is stored under that id. */
    @Override
    public Optional<Rider> findByUserId(long userId) {
        return findById(userId);
    }

    @Override
    public List<Rider> findAvailableForAssignment() {
        return filter(Rider::isAvailableForAssignment);
    }

    @Override
    public ObservableList<Rider> observableRiders() {
        return store.riderView();
    }

    // --- assignments ----------------------------------------------------------

    @Override
    public DeliveryAssignment saveAssignment(DeliveryAssignment assignment) {
        DeliveryAssignment previous =
                store.assignments().put(assignment.getId(), assignment);
        if (previous == null) {
            store.assignmentList().add(assignment);
            return assignment;
        }
        int index = store.assignmentList().indexOf(previous);
        if (index >= 0) {
            store.assignmentList().set(index, assignment);
        } else {
            store.assignmentList().add(assignment);
        }
        return assignment;
    }

    @Override
    public Optional<DeliveryAssignment> findAssignmentById(long assignmentId) {
        return Optional.ofNullable(store.assignments().get(assignmentId));
    }

    @Override
    public List<DeliveryAssignment> findAssignmentsByRiderId(long riderId) {
        return store.assignments().values().stream()
                .filter(assignment -> assignment.belongsTo(riderId))
                .sorted(NEWEST_ASSIGNMENT_FIRST)
                .toList();
    }

    @Override
    public Optional<DeliveryAssignment> findAssignmentByOrderId(long orderId) {
        return store.assignments().values().stream()
                .filter(assignment -> assignment.getOrderId() == orderId)
                .findFirst();
    }

    @Override
    public List<DeliveryAssignment> findCompletedAssignmentsByRiderId(long riderId) {
        return store.assignments().values().stream()
                .filter(assignment -> assignment.belongsTo(riderId) && assignment.isCompleted())
                .sorted(NEWEST_ASSIGNMENT_FIRST)
                .toList();
    }

    @Override
    public ObservableList<DeliveryAssignment> observableAssignments() {
        return store.assignmentView();
    }

    @Override
    public void clear() {
        super.clear();
        store.assignments().clear();
        store.assignmentList().clear();
    }
}
