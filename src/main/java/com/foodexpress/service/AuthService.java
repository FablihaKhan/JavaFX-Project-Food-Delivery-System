package com.foodexpress.service;

import com.foodexpress.dto.RegistrationRequest;
import com.foodexpress.exception.AuthException;
import com.foodexpress.exception.BusinessRuleException;
import com.foodexpress.exception.NotFoundException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.Address;
import com.foodexpress.model.Customer;
import com.foodexpress.model.Notification;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.NotificationType;
import com.foodexpress.repository.NotificationRepository;
import com.foodexpress.repository.UserRepository;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.IdGenerator;
import com.foodexpress.util.IdGenerator.Sequence;
import com.foodexpress.util.PasswordEncoder;
import com.foodexpress.validation.Validators;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sign-in, registration and sign-out.
 *
 * <p>Passwords are verified with BCrypt against the stored hash; the plain password is never
 * stored anywhere. Accounts created here live only for the current run, exactly like the
 * seeded demo accounts.</p>
 */
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** Deliberately vague so the screen cannot be used to discover which emails exist. */
    private static final String BAD_CREDENTIALS = "Incorrect email address or password.";

    private final UserRepository users;
    private final NotificationRepository notifications;
    private final SessionManager session;
    private final IdGenerator ids;

    public AuthService(UserRepository users, NotificationRepository notifications,
                       SessionManager session, IdGenerator ids) {
        this.users = users;
        this.notifications = notifications;
        this.session = session;
        this.ids = ids;
    }

    /**
     * Verifies credentials and starts a session.
     *
     * @return the signed-in user, so the caller can route on their role
     * @throws ValidationException when a field is empty or malformed
     * @throws AuthException when the credentials do not match or the account is blocked
     */
    public User login(String email, String rawPassword) {
        String normalisedEmail = Validators.requireEmail(email);
        Validators.requirePassword(rawPassword);

        User user = users.findByEmail(normalisedEmail)
                .orElseThrow(() -> new AuthException(BAD_CREDENTIALS));

        if (!PasswordEncoder.matches(rawPassword, user.getPasswordHash())) {
            log.debug("Failed sign-in attempt for {}", normalisedEmail);
            throw new AuthException(BAD_CREDENTIALS);
        }

        if (user.isBlocked()) {
            throw new AuthException(
                    "This account has been blocked by an administrator. Contact support for help.");
        }

        session.signIn(user);
        return user;
    }

    /**
     * Creates a customer account and signs them in.
     *
     * <p>Only customers can self-register: manager, rider and admin accounts are created by an
     * administrator, which in this demo means they come from {@code DemoDataLoader}.</p>
     *
     * @return the new customer, already signed in
     */
    public Customer register(RegistrationRequest request) {
        String fullName = Validators.requireText(request.fullName(), "Full name", 3, 60);
        String email = Validators.requireEmail(request.email());
        String phone = Validators.requirePhone(request.phone());
        String password = Validators.requirePassword(request.password());
        Validators.requireMatchingPasswords(password, request.confirmPassword());

        if (users.existsByEmail(email)) {
            throw new ValidationException(
                    "An account already exists for " + email + ". Try signing in instead.");
        }

        Customer customer = new Customer(ids.next(Sequence.USER), fullName, email,
                PasswordEncoder.hash(password), phone);

        if (request.hasAddress()) {
            Address address = new Address(ids.next(Sequence.ADDRESS), customer.getId(), "Home",
                    fullName, phone,
                    Validators.requireText(request.addressLine(), "Address", 5, 120),
                    Validators.requireText(request.area(), "Area", 2, 40),
                    request.city() == null || request.city().isBlank() ? "Dhaka"
                            : request.city().trim());
            address.setDefaultAddress(true);
            customer.addAddress(address);
        }

        users.save(customer);

        notifications.save(new Notification(ids.next(Sequence.NOTIFICATION), customer.getId(),
                NotificationType.ACCOUNT, "Welcome to FoodExpress",
                "Your account is ready. Use code WELCOME20 for 20% off your first order.", null));

        log.info("Registered new customer {} (in-memory, lost on restart)", email);
        session.signIn(customer);
        return customer;
    }

    /** Ends the current session. */
    public void logout() {
        session.signOut();
    }

    /**
     * Changes the signed-in user's password after checking the current one.
     */
    public void changePassword(String currentPassword, String newPassword,
                               String confirmPassword) {
        User user = session.requireCurrentUser();

        if (!PasswordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new AuthException("Your current password is not correct.");
        }
        String password = Validators.requirePassword(newPassword);
        Validators.requireMatchingPasswords(password, confirmPassword);

        if (PasswordEncoder.matches(password, user.getPasswordHash())) {
            throw new ValidationException("The new password must differ from the current one.");
        }

        user.setPasswordHash(PasswordEncoder.hash(password));
        users.save(user);
        log.info("Password changed for {}", user.getEmail());
    }

    // =========================================================================
    // The customer's own addresses
    // =========================================================================
    //
    // Addresses belong to the customer account rather than to any order, so they live with
    // the rest of the profile here.

    /** Adds a delivery address to the signed-in customer's account. */
    public Address addAddress(String label, String recipientName, String phone,
                              String addressLine, String area, String city,
                              String deliveryNote, boolean makeDefault) {
        Customer customer = session.requireCustomer();

        Address address = new Address(ids.next(Sequence.ADDRESS), customer.getId(),
                Validators.requireText(label, "Address label", 2, 20),
                Validators.requireText(recipientName, "Recipient name", 3, 60),
                Validators.requirePhone(phone),
                Validators.requireText(addressLine, "Address", 5, 120),
                Validators.requireText(area, "Area", 2, 40),
                city == null || city.isBlank() ? "Dhaka" : city.trim());
        address.setDeliveryNote(deliveryNote);

        customer.addAddress(address);
        if (makeDefault) {
            customer.setDefaultAddress(address.getId());
        }
        users.save(customer);
        return address;
    }

    /**
     * Removes an address.
     *
     * <p>The last address cannot be removed, because a customer with none could not check
     * out at all.</p>
     */
    public void removeAddress(long addressId) {
        Customer customer = session.requireCustomer();

        if (customer.getAddresses().size() <= 1) {
            throw new BusinessRuleException(
                    "This is your only address. Add another one before removing this.");
        }
        if (!customer.removeAddress(addressId)) {
            throw new NotFoundException("That address could not be found on your account.");
        }
        users.save(customer);
    }

    /** Makes one address the default choice at checkout. */
    public void setDefaultAddress(long addressId) {
        Customer customer = session.requireCustomer();

        customer.findAddress(addressId).orElseThrow(
                () -> new NotFoundException("That address could not be found on your account."));
        customer.setDefaultAddress(addressId);
        users.save(customer);
    }

    /** Updates the signed-in user's own profile details. */
    public User updateProfile(String fullName, String phone) {
        User user = session.requireCurrentUser();

        user.setFullName(Validators.requireText(fullName, "Full name", 3, 60));
        user.setPhone(Validators.requirePhone(phone));
        users.save(user);

        // Re-publish so anything bound to the session repaints with the new details.
        session.signIn(user);
        return user;
    }

}
