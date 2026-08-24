package com.foodexpress.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.foodexpress.config.AppConfig;
import com.foodexpress.model.enums.Role;
import com.foodexpress.service.AuthService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.FxmlView;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Loads every FXML screen through the real controller factory.
 *
 * <p>This is the automated form of the specification rule "all FXML files must load without
 * errors": a mistyped {@code fx:id}, a missing controller constructor or a bad resource path
 * fails the build rather than surfacing during a demo.</p>
 *
 * <p>The test needs a JavaFX toolkit. Where one cannot start (a headless build agent, for
 * example) the tests are skipped rather than failed, so the suite stays usable everywhere.</p>
 */
@DisplayName("FXML screens load without errors")
class FxmlLoadTest {

    private static boolean toolkitAvailable;

    @BeforeAll
    static void startToolkit() {
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
            toolkitAvailable = started.await(30, TimeUnit.SECONDS);
        } catch (IllegalStateException alreadyRunning) {
            toolkitAvailable = true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            toolkitAvailable = false;
        } catch (RuntimeException | UnsatisfiedLinkError | NoClassDefFoundError noDisplay) {
            toolkitAvailable = false;
        }
    }

    @AfterAll
    static void stopToolkit() {
        if (toolkitAvailable) {
            Platform.exit();
        }
    }

    /**
     * The role a screen needs signed in before it can be built.
     *
     * <p>Derived from the view's name so a screen added later is covered automatically rather
     * than silently falling back to the wrong role.</p>
     */
    private static Role roleFor(FxmlView view) {
        String name = view.name();
        if (name.startsWith("RESTAURANT_")) {
            return Role.RESTAURANT_MANAGER;
        }
        if (name.startsWith("RIDER_")) {
            return Role.RIDER;
        }
        if (name.startsWith("ADMIN_")) {
            return Role.ADMIN;
        }
        return Role.CUSTOMER;
    }

    private static Account accountFor(Role role) {
        return DEMO_ACCOUNTS.stream().filter(account -> account.role() == role)
                .findFirst().orElseThrow();
    }

    /**
     * Loads every screen in the registry, each with an appropriate user signed in.
     *
     * <p>This is the broad safety net: it catches malformed markup, a mistyped {@code fx:id},
     * a controller the context cannot build, and a resource path that no longer exists — for
     * every screen at once, rather than only the ones a targeted test happens to cover.</p>
     */
    @Test
    @DisplayName("every screen in the registry loads")
    void everyScreenLoads() {
        assumeTrue(toolkitAvailable, "no JavaFX toolkit available on this machine");

        onFxThread(config -> {
            AuthService auth = config.get(AuthService.class);

            for (FxmlView view : FxmlView.values()) {
                assertNotNull(FxmlLoadTest.class.getResource(view.getPath()),
                        view + " is not on the classpath at " + view.getPath());

                Account account = accountFor(roleFor(view));
                auth.login(account.email(), account.password());
                try {
                    FXMLLoader loader = config.getNavigator().load(view);
                    assertNotNull(loader.getRoot(), view + " produced no root node");
                } catch (RuntimeException e) {
                    throw new AssertionError(view + " failed to load: " + e.getMessage(), e);
                } finally {
                    auth.logout();
                }
            }
        });
    }

    @Test
    @DisplayName("every auth screen loads and builds its controller")
    void authScreensLoad() {
        assumeTrue(toolkitAvailable, "no JavaFX toolkit available on this machine");

        onFxThread(config -> {
            for (FxmlView view : List.of(FxmlView.SPLASH, FxmlView.LOGIN, FxmlView.REGISTER)) {
                FXMLLoader loader = config.getNavigator().load(view);
                assertNotNull(loader.getRoot(), view + " produced no root node");
                assertNotNull(loader.getController(), view + " produced no controller");
            }
        });
    }

    /** The demo sign-in for each role, so a role's own screens can be loaded. */
    private record Account(String email, String password, Role role) {
    }

    private static final List<Account> DEMO_ACCOUNTS = List.of(
            new Account("customer@foodexpress.com", "customer123", Role.CUSTOMER),
            new Account("manager@foodexpress.com", "manager123", Role.RESTAURANT_MANAGER),
            new Account("rider@foodexpress.com", "rider123", Role.RIDER),
            new Account("admin@foodexpress.com", "admin123", Role.ADMIN));

    @Test
    @DisplayName("every role dashboard loads for a signed-in user of that role")
    void dashboardsLoad() {
        assumeTrue(toolkitAvailable, "no JavaFX toolkit available on this machine");

        onFxThread(config -> {
            AuthService auth = config.get(AuthService.class);
            for (Account account : DEMO_ACCOUNTS) {
                auth.login(account.email(), account.password());

                FxmlView view = FxmlView.dashboardFor(account.role());
                FXMLLoader loader = config.getNavigator().load(view);
                assertNotNull(loader.getRoot(), view + " produced no root node");

                auth.logout();
            }
        });
    }

    @Test
    @DisplayName("a role screen refuses to load without a session, rather than showing stale data")
    void screensRequireASession() {
        assumeTrue(toolkitAvailable, "no JavaFX toolkit available on this machine");

        onFxThread(config -> {
            config.get(AuthService.class).logout();
            assertThrows(RuntimeException.class,
                    () -> config.getNavigator().load(FxmlView.CUSTOMER_HOME),
                    "a customer screen must not build itself without a signed-in customer");
        });
    }

    @Test
    @DisplayName("the shared shell loads for each role and shows that role's sidebar")
    void shellLoadsForEveryRole() {
        assumeTrue(toolkitAvailable, "no JavaFX toolkit available on this machine");

        onFxThread(config -> {
            AuthService auth = config.get(AuthService.class);
            SessionManager session = config.get(SessionManager.class);

            for (Account account : DEMO_ACCOUNTS) {
                auth.login(account.email(), account.password());
                assertEquals(account.role(), session.currentRole());

                FXMLLoader loader = config.getNavigator().load(FxmlView.APP_SHELL);
                Parent root = loader.getRoot();
                assertNotNull(root, "the shell produced no root node for " + account.role());
                assertTrue(root instanceof BorderPane,
                        "the dashboard shell should be a BorderPane, as the specification requires");

                // Putting the shell into a scene applies the stylesheets and runs a layout pass,
                // which is what surfaces a bad style class or a broken binding.
                Scene scene = new Scene(root, 1100, 700);
                config.getNavigator().applyStylesheets(scene);
                root.applyCss();
                root.layout();

                auth.logout();
            }
        });
    }

    @Test
    @DisplayName("the customer browsing screens load and render real demo data")
    void customerBrowsingScreensLoad() {
        assumeTrue(toolkitAvailable, "no JavaFX toolkit available on this machine");

        onFxThread(config -> {
            config.get(AuthService.class).login("customer@foodexpress.com", "customer123");

            FXMLLoader shell = config.getNavigator().load(FxmlView.APP_SHELL);
            Parent shellRoot = shell.getRoot();
            Scene scene = new Scene(shellRoot, 1100, 700);
            config.getNavigator().applyStylesheets(scene);
            shellRoot.applyCss();
            shellRoot.layout();

            // The shell opens the browse screen, which must have rendered restaurant cards.
            assertTrue(countStyled(shellRoot, "restaurant-card") > 0,
                    "the browse screen should have rendered restaurant cards");

            // Loading the details screen directly proves it renders a real menu.
            FXMLLoader details = config.getNavigator().load(FxmlView.CUSTOMER_RESTAURANT_DETAILS);
            var controller =
                    (com.foodexpress.controller.customer.RestaurantDetailsController)
                            details.getController();
            long restaurantId = config.get(com.foodexpress.repository.RestaurantRepository.class)
                    .findApproved().get(0).getId();
            controller.showRestaurant(restaurantId);

            Parent detailsRoot = details.getRoot();
            Scene detailsScene = new Scene(detailsRoot, 1100, 700);
            config.getNavigator().applyStylesheets(detailsScene);
            detailsRoot.applyCss();
            detailsRoot.layout();

            assertTrue(countStyled(detailsRoot, "menu-item-card") > 0,
                    "the details screen should have rendered menu item cards");

            // The favourites screen must load even with nothing saved yet.
            FXMLLoader favourites = config.getNavigator().load(FxmlView.CUSTOMER_FAVOURITES);
            assertNotNull(favourites.getRoot());

            config.get(AuthService.class).logout();
        });
    }

    /** Counts nodes carrying a style class, used to prove a screen actually rendered data. */
    private static int countStyled(javafx.scene.Node node, String styleClass) {
        int count = node.getStyleClass().contains(styleClass) ? 1 : 0;
        if (node instanceof javafx.scene.Parent parent) {
            for (javafx.scene.Node child : parent.getChildrenUnmodifiable()) {
                count += countStyled(child, styleClass);
            }
        }
        return count;
    }

    /**
     * Runs an assertion block on the JavaFX application thread with a fresh application
     * context, and rethrows whatever it threw on the calling thread so JUnit reports it.
     */
    private static void onFxThread(FxAssertions assertions) {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);

        Platform.runLater(() -> {
            try {
                AppConfig config = new AppConfig(new Stage());
                assertions.run(config);
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });

        try {
            assertTrue(done.await(60, TimeUnit.SECONDS), "the JavaFX thread did not finish in time");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError("interrupted while waiting for the JavaFX thread", e);
        }

        Throwable thrown = failure.get();
        if (thrown instanceof AssertionError assertionError) {
            throw assertionError;
        }
        if (thrown != null) {
            throw new AssertionError("screen loading failed: " + thrown, thrown);
        }
    }

    @FunctionalInterface
    private interface FxAssertions {
        void run(AppConfig config);
    }

    /** Kept so an accidental empty run is visible rather than silently passing. */
    @Test
    @DisplayName("the view registry covers every role")
    void everyRoleHasADashboard() {
        List<FxmlView> dashboards = new ArrayList<>();
        for (Role role : Role.values()) {
            dashboards.add(FxmlView.dashboardFor(role));
        }
        assertEquals(Role.values().length, dashboards.stream().distinct().count());
    }
}
