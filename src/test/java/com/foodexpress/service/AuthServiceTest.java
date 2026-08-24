package com.foodexpress.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.foodexpress.dto.RegistrationRequest;
import com.foodexpress.exception.AuthException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.Role;
import com.foodexpress.model.enums.UserStatus;
import com.foodexpress.TestFixture;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.PasswordEncoder;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("AuthService - sign-in, registration and sign-out")
class AuthServiceTest {

    private TestFixture fixture;
    private SessionManager session;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        fixture = TestFixture.loaded();
        session = new SessionManager();
        auth = new AuthService(fixture.users, fixture.notifications, session, fixture.ids);
    }

    @Nested
    @DisplayName("successful sign-in")
    class SuccessfulLogin {

        @Test
        @DisplayName("each demo account signs in and starts a session")
        void allDemoAccountsSignIn() {
            assertSignsIn("customer@foodexpress.com", "customer123", Role.CUSTOMER);
            assertSignsIn("manager@foodexpress.com", "manager123", Role.RESTAURANT_MANAGER);
            assertSignsIn("rider@foodexpress.com", "rider123", Role.RIDER);
            assertSignsIn("admin@foodexpress.com", "admin123", Role.ADMIN);
        }

        @Test
        @DisplayName("the email is matched case-insensitively and trimmed")
        void emailIsNormalised() {
            User user = auth.login("  CUSTOMER@FoodExpress.COM  ", "customer123");
            assertEquals("customer@foodexpress.com", user.getEmail());
        }

        @Test
        @DisplayName("signing in publishes the user on the session")
        void sessionIsPopulated() {
            assertFalse(session.isSignedIn());
            User user = auth.login("admin@foodexpress.com", "admin123");

            assertTrue(session.isSignedIn());
            assertEquals(user, session.requireCurrentUser());
            assertEquals(Role.ADMIN, session.currentRole());
            assertTrue(session.hasRole(Role.ADMIN));
        }

        private void assertSignsIn(String email, String password, Role expectedRole) {
            User user = auth.login(email, password);
            assertEquals(expectedRole, user.getRole());
            assertEquals(user, session.requireCurrentUser());
            auth.logout();
        }
    }

    @Nested
    @DisplayName("rejected sign-in")
    class FailedLogin {

        @Test
        @DisplayName("a wrong password is rejected and no session is started")
        void wrongPassword() {
            AuthException e = assertThrows(AuthException.class,
                    () -> auth.login("customer@foodexpress.com", "not-the-password"));
            assertEquals("Incorrect email address or password.", e.getMessage());
            assertFalse(session.isSignedIn());
        }

        @Test
        @DisplayName("an unknown email is rejected with the same message as a wrong password")
        void unknownEmail() {
            AuthException e = assertThrows(AuthException.class,
                    () -> auth.login("nobody@foodexpress.com", "customer123"));
            assertEquals("Incorrect email address or password.", e.getMessage(),
                    "the message must not reveal whether the account exists");
            assertFalse(session.isSignedIn());
        }

        @Test
        @DisplayName("an empty or malformed email is a validation problem, not an auth one")
        void malformedInput() {
            assertThrows(ValidationException.class, () -> auth.login("", "customer123"));
            assertThrows(ValidationException.class, () -> auth.login("not-an-email", "customer123"));
            assertThrows(ValidationException.class,
                    () -> auth.login("customer@foodexpress.com", ""));
            assertFalse(session.isSignedIn());
        }

        @Test
        @DisplayName("a blocked account cannot sign in even with the correct password")
        void blockedAccount() {
            User customer = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
            customer.setStatus(UserStatus.BLOCKED);
            fixture.users.save(customer);

            AuthException e = assertThrows(AuthException.class,
                    () -> auth.login("customer@foodexpress.com", "customer123"));
            assertTrue(e.getMessage().contains("blocked"), e.getMessage());
            assertFalse(session.isSignedIn());
        }

        @Test
        @DisplayName("unblocking restores access")
        void unblockingRestoresAccess() {
            User customer = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
            customer.setStatus(UserStatus.BLOCKED);
            fixture.users.save(customer);
            assertThrows(AuthException.class,
                    () -> auth.login("customer@foodexpress.com", "customer123"));

            customer.setStatus(UserStatus.ACTIVE);
            fixture.users.save(customer);
            assertDoesNotThrow(() -> auth.login("customer@foodexpress.com", "customer123"));
        }
    }

    @Nested
    @DisplayName("role-based routing")
    class RoleRouting {

        @Test
        @DisplayName("each role routes to its own dashboard")
        void routesByRole() {
            assertEquals(FxmlView.CUSTOMER_HOME, FxmlView.dashboardFor(Role.CUSTOMER));
            assertEquals(FxmlView.RESTAURANT_DASHBOARD,
                    FxmlView.dashboardFor(Role.RESTAURANT_MANAGER));
            assertEquals(FxmlView.RIDER_DASHBOARD, FxmlView.dashboardFor(Role.RIDER));
            assertEquals(FxmlView.ADMIN_DASHBOARD, FxmlView.dashboardFor(Role.ADMIN));
        }

        @Test
        @DisplayName("no two roles share a dashboard")
        void dashboardsAreDistinct() {
            long distinct = java.util.Arrays.stream(Role.values())
                    .map(FxmlView::dashboardFor).distinct().count();
            assertEquals(Role.values().length, distinct);
        }

        @Test
        @DisplayName("the session exposes the typed profile matching the role")
        void typedSessionAccessors() {
            auth.login("customer@foodexpress.com", "customer123");
            assertDoesNotThrow(session::requireCustomer);
            assertThrows(AuthException.class, session::requireRider);
            assertThrows(AuthException.class, session::requireAdmin);

            auth.logout();
            auth.login("manager@foodexpress.com", "manager123");
            assertDoesNotThrow(session::requireManager);
            assertThrows(AuthException.class, session::requireCustomer);

            auth.logout();
            auth.login("rider@foodexpress.com", "rider123");
            assertDoesNotThrow(session::requireRider);

            auth.logout();
            auth.login("admin@foodexpress.com", "admin123");
            assertDoesNotThrow(session::requireAdmin);
            assertThrows(AuthException.class, session::requireManager);
        }
    }

    @Nested
    @DisplayName("registration")
    class Registration {

        @Test
        @DisplayName("a new customer is created, signed in and can sign in again")
        void successfulRegistration() {
            long usersBefore = fixture.users.count();

            Customer customer = auth.register(new RegistrationRequest(
                    "Nabila Karim", "nabila@example.com", "01755667788",
                    "secret123", "secret123",
                    "House 7, Road 2", "Banasree", "Dhaka"));

            assertEquals(usersBefore + 1, fixture.users.count());
            assertEquals(Role.CUSTOMER, customer.getRole());
            assertEquals("nabila@example.com", customer.getEmail());
            assertEquals(customer, session.requireCurrentUser());

            auth.logout();
            assertDoesNotThrow(() -> auth.login("nabila@example.com", "secret123"));
        }

        @Test
        @DisplayName("the supplied address becomes the customer's default")
        void addressBecomesDefault() {
            Customer customer = auth.register(new RegistrationRequest(
                    "Nabila Karim", "nabila@example.com", "01755667788",
                    "secret123", "secret123",
                    "House 7, Road 2", "Banasree", "Dhaka"));

            assertEquals(1, customer.getAddresses().size());
            assertTrue(customer.getDefaultAddress().isPresent());
            assertEquals("Banasree", customer.getDefaultAddress().orElseThrow().getArea());
        }

        @Test
        @DisplayName("registering without an address is allowed")
        void addressIsOptional() {
            Customer customer = auth.register(RegistrationRequest.withoutAddress(
                    "Nabila Karim", "nabila@example.com", "01755667788",
                    "secret123", "secret123"));

            assertTrue(customer.getAddresses().isEmpty());
        }

        @Test
        @DisplayName("the password is stored only as a BCrypt hash")
        void passwordIsHashed() {
            Customer customer = auth.register(RegistrationRequest.withoutAddress(
                    "Nabila Karim", "nabila@example.com", "01755667788",
                    "secret123", "secret123"));

            assertNotEquals("secret123", customer.getPasswordHash());
            assertTrue(customer.getPasswordHash().startsWith("$2a$"));
            assertTrue(PasswordEncoder.matches("secret123", customer.getPasswordHash()));
        }

        @Test
        @DisplayName("a duplicate email is rejected and nothing is created")
        void duplicateEmail() {
            long usersBefore = fixture.users.count();

            ValidationException e = assertThrows(ValidationException.class,
                    () -> auth.register(RegistrationRequest.withoutAddress(
                            "Someone Else", "customer@foodexpress.com", "01755667788",
                            "secret123", "secret123")));

            assertTrue(e.getMessage().contains("already exists"), e.getMessage());
            assertEquals(usersBefore, fixture.users.count());
        }

        @Test
        @DisplayName("mismatched passwords are rejected")
        void mismatchedPasswords() {
            assertThrows(ValidationException.class,
                    () -> auth.register(RegistrationRequest.withoutAddress(
                            "Nabila Karim", "nabila@example.com", "01755667788",
                            "secret123", "different123")));
        }

        @Test
        @DisplayName("a short password, bad email or bad phone is rejected")
        void fieldValidation() {
            assertThrows(ValidationException.class,
                    () -> auth.register(RegistrationRequest.withoutAddress(
                            "Nabila Karim", "nabila@example.com", "01755667788", "abc", "abc")));
            assertThrows(ValidationException.class,
                    () -> auth.register(RegistrationRequest.withoutAddress(
                            "Nabila Karim", "not-an-email", "01755667788",
                            "secret123", "secret123")));
            assertThrows(ValidationException.class,
                    () -> auth.register(RegistrationRequest.withoutAddress(
                            "Nabila Karim", "nabila@example.com", "12345",
                            "secret123", "secret123")));
            assertThrows(ValidationException.class,
                    () -> auth.register(RegistrationRequest.withoutAddress(
                            "N", "nabila@example.com", "01755667788",
                            "secret123", "secret123")));
        }

        @Test
        @DisplayName("a welcome notification is created for the new customer")
        void welcomeNotification() {
            Customer customer = auth.register(RegistrationRequest.withoutAddress(
                    "Nabila Karim", "nabila@example.com", "01755667788",
                    "secret123", "secret123"));

            assertFalse(fixture.notifications.findByUserId(customer.getId()).isEmpty());
        }

        @Test
        @DisplayName("a registered account does not survive a demo-data reset")
        void registrationIsSessionOnly() {
            auth.register(RegistrationRequest.withoutAddress(
                    "Nabila Karim", "nabila@example.com", "01755667788",
                    "secret123", "secret123"));
            assertTrue(fixture.users.existsByEmail("nabila@example.com"));

            fixture.resetter.reset();

            assertFalse(fixture.users.existsByEmail("nabila@example.com"));
        }
    }

    @Nested
    @DisplayName("sign-out and profile")
    class SignOutAndProfile {

        @Test
        @DisplayName("signing out clears the session")
        void logoutClearsSession() {
            auth.login("customer@foodexpress.com", "customer123");
            assertTrue(session.isSignedIn());

            auth.logout();

            assertFalse(session.isSignedIn());
            assertTrue(session.findCurrentUser().isEmpty());
            assertThrows(AuthException.class, session::requireCurrentUser);
        }

        @Test
        @DisplayName("signing out twice is harmless")
        void logoutIsIdempotent() {
            auth.login("customer@foodexpress.com", "customer123");
            auth.logout();
            assertDoesNotThrow(auth::logout);
            assertFalse(session.isSignedIn());
        }

        @Test
        @DisplayName("the account still exists after signing out")
        void logoutDoesNotDeleteTheAccount() {
            auth.login("customer@foodexpress.com", "customer123");
            long usersBefore = fixture.users.count();

            auth.logout();

            assertEquals(usersBefore, fixture.users.count());
            assertDoesNotThrow(() -> auth.login("customer@foodexpress.com", "customer123"));
        }

        @Test
        @DisplayName("a password change requires the current password and takes effect")
        void changePassword() {
            auth.login("customer@foodexpress.com", "customer123");

            assertThrows(AuthException.class,
                    () -> auth.changePassword("wrong", "newpass123", "newpass123"));
            assertThrows(ValidationException.class,
                    () -> auth.changePassword("customer123", "newpass123", "different123"));
            assertThrows(ValidationException.class,
                    () -> auth.changePassword("customer123", "customer123", "customer123"));

            auth.changePassword("customer123", "newpass123", "newpass123");
            auth.logout();

            assertThrows(AuthException.class,
                    () -> auth.login("customer@foodexpress.com", "customer123"));
            assertDoesNotThrow(() -> auth.login("customer@foodexpress.com", "newpass123"));
        }

        @Test
        @DisplayName("a profile update validates its fields and persists for the session")
        void updateProfile() {
            auth.login("customer@foodexpress.com", "customer123");

            auth.updateProfile("Ayesha R. Rahman", "01712345679");

            User reloaded = fixture.users.findByEmail("customer@foodexpress.com").orElseThrow();
            assertEquals("Ayesha R. Rahman", reloaded.getFullName());
            assertEquals("01712345679", reloaded.getPhone());

            assertThrows(ValidationException.class, () -> auth.updateProfile("A", "01712345679"));
            assertThrows(ValidationException.class,
                    () -> auth.updateProfile("Ayesha Rahman", "123"));
        }

        @Test
        @DisplayName("profile actions require a session")
        void profileActionsNeedASession() {
            assertThrows(AuthException.class,
                    () -> auth.updateProfile("Someone", "01712345678"));
            assertThrows(AuthException.class,
                    () -> auth.changePassword("a", "bbbbbb", "bbbbbb"));
        }
    }
}
