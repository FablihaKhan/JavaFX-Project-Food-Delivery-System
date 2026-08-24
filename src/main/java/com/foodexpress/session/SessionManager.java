package com.foodexpress.session;

import java.util.Optional;

import com.foodexpress.exception.AuthException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.RestaurantManager;
import com.foodexpress.model.Rider;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.Role;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Holds the user who is currently signed in.
 *
 * <p>There is exactly one instance per run, created by {@code AppConfig}. The current user is
 * exposed as an observable property so a top bar or sidebar can bind to it and update itself
 * when the user signs in, edits their profile, or signs out.</p>
 *
 * <p>Nothing about a session is persisted; closing the application signs everyone out.</p>
 */
public final class SessionManager {

    private static final Logger log = LoggerFactory.getLogger(SessionManager.class);

    private final ObjectProperty<User> currentUser = new SimpleObjectProperty<>(this, "currentUser");

    /** Starts a session for the given user. */
    public void signIn(User user) {
        currentUser.set(user);
        log.info("Signed in: {} ({})", user.getEmail(), user.getRole());
    }

    /** Ends the current session. Safe to call when nobody is signed in. */
    public void signOut() {
        User user = currentUser.get();
        if (user != null) {
            log.info("Signed out: {}", user.getEmail());
        }
        currentUser.set(null);
    }

    public boolean isSignedIn() {
        return currentUser.get() != null;
    }

    public Optional<User> findCurrentUser() {
        return Optional.ofNullable(currentUser.get());
    }

    /**
     * The signed-in user.
     *
     * @throws AuthException when nobody is signed in, which indicates a screen was reached
     *         without going through the sign-in flow
     */
    public User requireCurrentUser() {
        User user = currentUser.get();
        if (user == null) {
            throw new AuthException("Your session has ended. Please sign in again.");
        }
        return user;
    }

    public long requireCurrentUserId() {
        return requireCurrentUser().getId();
    }

    public Role currentRole() {
        return findCurrentUser().map(User::getRole).orElse(null);
    }

    public boolean hasRole(Role role) {
        return currentRole() == role;
    }

    /** The signed-in user as a {@link Customer}. */
    public Customer requireCustomer() {
        User user = requireCurrentUser();
        if (!(user instanceof Customer customer)) {
            throw new AuthException("This screen is only available to customers.");
        }
        return customer;
    }

    /** The signed-in user as a {@link RestaurantManager}. */
    public RestaurantManager requireManager() {
        User user = requireCurrentUser();
        if (!(user instanceof RestaurantManager manager)) {
            throw new AuthException("This screen is only available to restaurant managers.");
        }
        return manager;
    }

    /** The signed-in user as a {@link Rider}. */
    public Rider requireRider() {
        User user = requireCurrentUser();
        if (!(user instanceof Rider rider)) {
            throw new AuthException("This screen is only available to riders.");
        }
        return rider;
    }

    /** Fails unless an administrator is signed in. */
    public User requireAdmin() {
        User user = requireCurrentUser();
        if (user.getRole() != Role.ADMIN) {
            throw new AuthException("This screen is only available to administrators.");
        }
        return user;
    }

    /** Observable current user, for binding a top bar or avatar to the session. */
    public ReadOnlyObjectProperty<User> currentUserProperty() {
        return currentUser;
    }
}
