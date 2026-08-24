package com.foodexpress.repository;

import java.util.List;
import java.util.Optional;

import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Rider;

import javafx.collections.ObservableList;

/**
 * Storage contract for riders and their delivery assignments.
 *
 * <p>Assignments live here rather than in their own repository because they exist only as the
 * link between a rider and an order and are always queried by rider or by order.</p>
 */
public interface RiderRepository extends CrudRepository<Rider> {

    /** A rider is also a user; this looks the rider profile up by that shared id. */
    Optional<Rider> findByUserId(long userId);

    /** Approved riders who are online and can take a delivery right now. */
    List<Rider> findAvailableForAssignment();

    ObservableList<Rider> observableRiders();

    // --- assignments ----------------------------------------------------------

    DeliveryAssignment saveAssignment(DeliveryAssignment assignment);

    Optional<DeliveryAssignment> findAssignmentById(long assignmentId);

    /** One rider's assignments, newest first. */
    List<DeliveryAssignment> findAssignmentsByRiderId(long riderId);

    Optional<DeliveryAssignment> findAssignmentByOrderId(long orderId);

    /** A rider's completed deliveries, newest first. */
    List<DeliveryAssignment> findCompletedAssignmentsByRiderId(long riderId);

    ObservableList<DeliveryAssignment> observableAssignments();
}
