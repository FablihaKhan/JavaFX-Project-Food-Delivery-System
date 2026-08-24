package com.foodexpress.service;

import java.util.Comparator;
import java.util.List;

import com.foodexpress.data.DemoDataResetter;
import com.foodexpress.data.DemoDataStore;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.model.Complaint;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.ComplaintStatus;
import com.foodexpress.model.enums.NotificationType;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.model.enums.RestaurantApprovalStatus;
import com.foodexpress.model.enums.RiderApprovalStatus;
import com.foodexpress.model.enums.Role;
import com.foodexpress.model.enums.UserStatus;
import com.foodexpress.repository.RestaurantRepository;
import com.foodexpress.repository.RiderRepository;
import com.foodexpress.repository.UserRepository;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Everything the administrator can do to the platform.
 *
 * <p>Blocking an account, approving a restaurant or a rider, assigning a delivery, handling a
 * complaint, and resetting the whole demo dataset. Rider assignment is delegated to
 * {@link RiderService}, which owns the assignment lifecycle.</p>
 */
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    private final UserRepository users;
    private final RestaurantRepository restaurants;
    private final RiderRepository riders;
    private final OrderService orderService;
    private final RiderService riderService;
    private final NotificationService notificationService;
    private final DemoDataStore store;
    private final DemoDataResetter resetter;
    private final CartService cartService;
    private final IdGenerator ids;

    public AdminService(UserRepository users, RestaurantRepository restaurants,
                        RiderRepository riders, OrderService orderService,
                        RiderService riderService, NotificationService notificationService,
                        DemoDataStore store, DemoDataResetter resetter, CartService cartService,
                        IdGenerator ids) {
        this.users = users;
        this.restaurants = restaurants;
        this.riders = riders;
        this.orderService = orderService;
        this.riderService = riderService;
        this.notificationService = notificationService;
        this.store = store;
        this.resetter = resetter;
        this.cartService = cartService;
        this.ids = ids;
    }

    // =========================================================================
    // Users
    // =========================================================================

    public List<User> allUsers() {
        return users.findAll();
    }

    public List<User> usersOfRole(Role role) {
        return users.findByRole(role);
    }

    public User requireUser(long userId) {
        return users.findById(userId).orElseThrow(
                () -> new NotFoundException("That account could not be found."));
    }

    /**
     * Blocks or unblocks an account.
     *
     * <p>A blocked user cannot sign in. The last remaining administrator cannot be blocked, so
     * the demo can never lock itself out.</p>
     *
     * @return the account's status after the call
     */
    public UserStatus setBlocked(long userId, boolean blocked) {
        User user = requireUser(userId);

        if (blocked && user.getRole() == Role.ADMIN) {
            long activeAdmins = users.findByRole(Role.ADMIN).stream()
                    .filter(admin -> !admin.isBlocked())
                    .count();
            if (activeAdmins <= 1) {
                throw new BusinessRuleException(
                        "This is the only active administrator account and cannot be blocked.");
            }
        }

        user.setStatus(blocked ? UserStatus.BLOCKED : UserStatus.ACTIVE);
        users.save(user);

        // A blocked rider must not stay online and keep receiving deliveries.
        if (blocked && user instanceof Rider rider) {
            rider.setOnline(false);
            riders.save(rider);
        }
        // A blocked customer's cart is meaningless; drop it so nothing lingers.
        if (blocked && user.getRole() == Role.CUSTOMER) {
            cartService.discardCart(user.getId());
        }

        notificationService.notify(user.getId(), NotificationType.ACCOUNT,
                blocked ? "Account blocked" : "Account restored",
                blocked
                        ? "An administrator has blocked this account. Contact support for help."
                        : "An administrator has restored access to this account.",
                null);

        log.info("Account {} {}", user.getEmail(), blocked ? "blocked" : "unblocked");
        return user.getStatus();
    }

    public UserStatus toggleBlocked(long userId) {
        return setBlocked(userId, !requireUser(userId).isBlocked());
    }

    // =========================================================================
    // Restaurants
    // =========================================================================

    public List<Restaurant> allRestaurants() {
        return restaurants.findAll();
    }

    public List<Restaurant> restaurantsAwaitingApproval() {
        return restaurants.findAll().stream()
                .filter(restaurant ->
                        restaurant.getApprovalStatus() == RestaurantApprovalStatus.PENDING)
                .toList();
    }

    /**
     * Approves or rejects a restaurant.
     *
     * <p>Only an approved restaurant is visible to customers, so this is the switch that puts
     * a new restaurant live.</p>
     */
    public Restaurant setRestaurantApproval(long restaurantId,
                                            RestaurantApprovalStatus status) {
        Restaurant restaurant = restaurants.findById(restaurantId).orElseThrow(
                () -> new NotFoundException("That restaurant could not be found."));

        restaurant.setApprovalStatus(status);
        if (status != RestaurantApprovalStatus.APPROVED) {
            // A restaurant that is not approved must not appear open to customers.
            restaurant.setOpen(false);
        }
        restaurants.save(restaurant);

        if (restaurant.getManagerId() != null) {
            notificationService.notify(restaurant.getManagerId(), NotificationType.ACCOUNT,
                    switch (status) {
                        case APPROVED -> "Your restaurant is live";
                        case REJECTED -> "Your application was rejected";
                        case PENDING -> "Your restaurant is under review";
                    },
                    switch (status) {
                        case APPROVED -> restaurant.getName()
                                + " has been approved and is now visible to customers. Open the "
                                + "restaurant when you are ready to take orders.";
                        case REJECTED -> restaurant.getName()
                                + " was not approved. Contact support to find out more.";
                        case PENDING -> restaurant.getName()
                                + " is being reviewed by an administrator.";
                    }, null);
        }

        log.info("Restaurant {} set to {}", restaurant.getName(), status);
        return restaurant;
    }

    // =========================================================================
    // Riders
    // =========================================================================

    public List<Rider> allRiders() {
        return riders.findAll();
    }

    public List<Rider> ridersAwaitingApproval() {
        return riders.findAll().stream()
                .filter(rider -> rider.getApprovalStatus() == RiderApprovalStatus.PENDING)
                .toList();
    }

    /**
     * Approves or suspends a rider.
     *
     * <p>A suspended rider is taken offline at once so no further delivery can reach them.</p>
     */
    public Rider setRiderApproval(long riderId, RiderApprovalStatus status) {
        Rider rider = riderService.require(riderId);

        rider.setApprovalStatus(status);
        if (!status.canDeliver()) {
            rider.setOnline(false);
        }
        riders.save(rider);
        users.save(rider);

        notificationService.notify(rider.getId(), NotificationType.ACCOUNT,
                switch (status) {
                    case APPROVED -> "You are approved to deliver";
                    case SUSPENDED -> "Your rider account is suspended";
                    case PENDING -> "Your rider account is under review";
                },
                switch (status) {
                    case APPROVED -> "You can now go online and start accepting deliveries.";
                    case SUSPENDED -> "You have been taken offline and cannot accept deliveries. "
                            + "Contact support to find out more.";
                    case PENDING -> "An administrator is reviewing your rider account.";
                }, null);

        log.info("Rider {} set to {}", rider.getFullName(), status);
        return rider;
    }

    // =========================================================================
    // Orders and assignment
    // =========================================================================

    public List<Order> allOrders() {
        return orderService.allOrders();
    }

    /** Orders waiting for the admin to find them a rider. */
    public List<Order> ordersAwaitingRider() {
        return orderService.byStatus(OrderStatus.READY_FOR_PICKUP);
    }

    /** Hands a ready order to an online rider. */
    public DeliveryAssignment assignRider(long orderId, long riderId, User admin) {
        return riderService.assignRider(orderId, riderId, admin);
    }

    /** Riders an admin can choose from right now. */
    public List<Rider> assignableRiders() {
        return riderService.availableRiders();
    }

    // =========================================================================
    // Complaints
    // =========================================================================

    /** Complaints, newest first. */
    public List<Complaint> allComplaints() {
        return store.complaints().values().stream()
                .sorted(Comparator.comparing(Complaint::getCreatedAt).reversed())
                .toList();
    }

    public List<Complaint> openComplaints() {
        return allComplaints().stream().filter(Complaint::isOpen).toList();
    }

    public Complaint requireComplaint(long complaintId) {
        Complaint complaint = store.complaints().get(complaintId);
        if (complaint == null) {
            throw new NotFoundException("That complaint could not be found.");
        }
        return complaint;
    }

    /** Moves a complaint along and tells the person who raised it. */
    public Complaint updateComplaint(long complaintId, ComplaintStatus status, String note) {
        Complaint complaint = requireComplaint(complaintId);

        complaint.setResolutionNote(note);
        complaint.setStatus(status);
        refreshComplaintInList(complaint);

        if (status == ComplaintStatus.RESOLVED || status == ComplaintStatus.DISMISSED) {
            notificationService.notify(complaint.getRaisedByUserId(), NotificationType.SYSTEM,
                    "Your complaint was " + status.getLabel().toLowerCase(),
                    "\"" + complaint.getSubject() + "\" has been "
                            + status.getLabel().toLowerCase() + "."
                            + (note == null || note.isBlank() ? "" : " " + note),
                    complaint.getOrderId());
        }
        return complaint;
    }

    /** Raises a complaint, used by the customer's order screens. */
    public Complaint raiseComplaint(Order order, User raisedBy, String subject, String details) {
        Complaint complaint = new Complaint(ids.next(Sequence.COMPLAINT),
                order == null ? null : order.getId(),
                order == null ? null : order.getOrderNumber(),
                raisedBy.getId(), raisedBy.getFullName(), subject, details);

        store.complaints().put(complaint.getId(), complaint);
        store.complaintList().add(complaint);
        return complaint;
    }

    /**
     * Re-sets the complaint in the observable list so bound screens repaint. The object is
     * mutated in place, which an {@code ObservableList} cannot detect on its own.
     */
    private void refreshComplaintInList(Complaint complaint) {
        int index = store.complaintList().indexOf(complaint);
        if (index >= 0) {
            store.complaintList().set(index, complaint);
        }
    }

    // =========================================================================
    // Demo data
    // =========================================================================

    /**
     * Restores the original demo dataset.
     *
     * <p>Live carts are discarded too: they hold ids from the previous dataset and would point
     * at menu items that no longer exist.</p>
     */
    public void resetDemoData() {
        cartService.discardAllCarts();
        resetter.reset();
        log.info("Demo data reset by an administrator");
    }
}
