package com.foodexpress.controller.common;

import java.util.ArrayList;
import java.util.List;

import com.foodexpress.model.User;
import com.foodexpress.model.enums.Role;
import com.foodexpress.service.AuthService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The dashboard frame shared by all four roles.
 *
 * <p>A {@code BorderPane} with one reusable sidebar, one top bar and a content area. The
 * sidebar entries come from {@link #navItemsFor(Role)}, so adding a screen is a one-line change
 * rather than a new shell per role.</p>
 *
 * <p>The controller performs no business logic: it swaps screens through the
 * {@link ContentRouter} and signs the user out.</p>
 */
public class AppShellController implements ContentRouter.HeaderSink {

    private final SessionManager session;
    private final AuthService authService;
    private final Navigator navigator;
    private final ContentRouter router;

    @FXML private Label roleLabel;
    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;
    @FXML private Label userNameLabel;
    @FXML private Label userEmailLabel;
    @FXML private Label avatarLabel;
    @FXML private Label dataNoteLabel;
    @FXML private VBox navBox;
    @FXML private HBox topBarActions;
    @FXML private StackPane contentArea;
    @FXML private Button signOutButton;

    private final List<Button> navButtons = new ArrayList<>();
    private List<NavItem> navItems = List.of();

    public AppShellController(SessionManager session, AuthService authService,
                              Navigator navigator, ContentRouter router) {
        this.session = session;
        this.authService = authService;
        this.navigator = navigator;
        this.router = router;
    }

    @FXML
    private void initialize() {
        User user = session.requireCurrentUser();

        roleLabel.setText(user.getRole().getLabel().toUpperCase());
        userNameLabel.setText(user.getFullName());
        userEmailLabel.setText(user.getEmail());
        avatarLabel.setText(user.getInitials());
        dataNoteLabel.setText("Demo data lives in memory and resets when the app restarts.");

        signOutButton.setOnAction(event -> onSignOut());

        router.attach(contentArea, topBarActions, this);
        buildSidebar(navItemsFor(user.getRole()));
    }

    /** The sidebar entries for a role. New screens are added to these lists. */
    private static List<NavItem> navItemsFor(Role role) {
        return switch (role) {
            case CUSTOMER -> List.of(
                    new NavItem("🍽", "Browse", FxmlView.CUSTOMER_HOME,
                            "Browse restaurants", "Find something to eat near you"),
                    new NavItem("🛒", "Cart", FxmlView.CUSTOMER_CART,
                            "Your cart", "Review your items before checking out"),
                    new NavItem("🧾", "Orders", FxmlView.CUSTOMER_ORDERS,
                            "Your orders", "Track what is on its way"),
                    new NavItem("♥", "Favourites", FxmlView.CUSTOMER_FAVOURITES,
                            "Favourites", "The places you keep coming back to"),
                    new NavItem("🔔", "Notifications", FxmlView.CUSTOMER_NOTIFICATIONS,
                            "Notifications", "Updates about your orders"),
                    new NavItem("👤", "Profile", FxmlView.CUSTOMER_PROFILE,
                            "Your profile", "Details, password and addresses"));
            case RESTAURANT_MANAGER -> List.of(
                    new NavItem("📊", "Dashboard", FxmlView.RESTAURANT_DASHBOARD,
                            "Restaurant dashboard", "Today at a glance"),
                    new NavItem("🧾", "Orders", FxmlView.RESTAURANT_ORDERS,
                            "Incoming orders", "Accept, prepare and hand over"),
                    new NavItem("📋", "Menu", FxmlView.RESTAURANT_MENU,
                            "Menu management", "Add, edit and switch items on or off"),
                    new NavItem("📈", "Sales", FxmlView.RESTAURANT_SALES,
                            "Sales analytics", "How the restaurant is doing"),
                    new NavItem("⭐", "Reviews", FxmlView.RESTAURANT_REVIEWS,
                            "Reviews", "What your customers said"),
                    new NavItem("🏪", "Profile", FxmlView.RESTAURANT_PROFILE,
                            "Restaurant profile", "Details, fees and opening state"));
            case RIDER -> List.of(
                    new NavItem("🛵", "Dashboard", FxmlView.RIDER_DASHBOARD,
                            "Rider dashboard", "Your current delivery at a glance"),
                    new NavItem("📦", "History", FxmlView.RIDER_HISTORY,
                            "Delivery history", "Everything you have delivered"),
                    new NavItem("💰", "Earnings", FxmlView.RIDER_EARNINGS,
                            "Earnings", "Your demo earnings and performance"));
            case ADMIN -> List.of(
                    new NavItem("📈", "Dashboard", FxmlView.ADMIN_DASHBOARD,
                            "Platform dashboard", "Everything happening on FoodExpress"),
                    new NavItem("🛵", "Assign riders", FxmlView.ADMIN_ASSIGNMENT,
                            "Rider assignment", "Give ready orders to online riders"),
                    new NavItem("🧾", "Orders", FxmlView.ADMIN_ORDERS,
                            "Order monitoring", "Every order on the platform"),
                    new NavItem("👥", "Users", FxmlView.ADMIN_USERS,
                            "User management", "Block or restore any account"),
                    new NavItem("🏪", "Restaurants", FxmlView.ADMIN_RESTAURANTS,
                            "Restaurant management", "Approve, reject and monitor restaurants"),
                    new NavItem("🏍", "Riders", FxmlView.ADMIN_RIDERS,
                            "Rider management", "Approve, suspend and monitor riders"),
                    new NavItem("🎁", "Coupons", FxmlView.ADMIN_COUPONS,
                            "Coupon management", "Create and switch off discount codes"),
                    new NavItem("📣", "Complaints", FxmlView.ADMIN_COMPLAINTS,
                            "Complaints", "What customers have reported"),
                    new NavItem("📊", "Analytics", FxmlView.ADMIN_ANALYTICS,
                            "Analytics", "Revenue, outcomes and rider performance"));
        };
    }

    private void buildSidebar(List<NavItem> items) {
        navItems = items;
        navBox.getChildren().clear();
        navButtons.clear();

        for (NavItem item : items) {
            Button button = new Button(item.buttonText());
            button.getStyleClass().add("nav-button");
            button.setOnAction(event -> select(item));
            navBox.getChildren().add(button);
            navButtons.add(button);
        }

        if (!items.isEmpty()) {
            select(items.get(0));
        }
    }

    /** Opens a sidebar destination and marks its button active. */
    private void select(NavItem item) {
        int index = navItems.indexOf(item);
        for (int i = 0; i < navButtons.size(); i++) {
            navButtons.get(i).getStyleClass().remove("active");
            if (i == index) {
                navButtons.get(i).getStyleClass().add("active");
            }
        }
        router.showRoot(item.view(), item.title(), item.subtitle());
    }

    @Override
    public void setHeader(String title, String subtitle) {
        titleLabel.setText(title);
        subtitleLabel.setText(subtitle == null ? "" : subtitle);
    }

    private void onSignOut() {
        boolean confirmed = AlertUtil.confirm("Sign out of FoodExpress?",
                "You will be returned to the sign-in screen. Demo data stays loaded for the "
                        + "rest of this session.", "Sign out");
        if (!confirmed) {
            return;
        }
        authService.logout();
        navigator.navigate(FxmlView.LOGIN);
    }
}
