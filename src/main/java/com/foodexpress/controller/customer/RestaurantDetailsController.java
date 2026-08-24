package com.foodexpress.controller.customer;

import java.util.List;
import java.util.Optional;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Customer;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.service.CartService;
import com.foodexpress.service.MenuService;
import com.foodexpress.service.MenuService.MenuSection;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * One restaurant's profile and menu.
 *
 * <p>The menu comes from {@link MenuService} grouped into its categories; adding to the cart
 * goes through {@link CartService}, which owns the single-restaurant rule. When that rule is
 * broken the service raises {@link CartService.CrossRestaurantException} and this screen asks
 * the customer whether to clear the cart.</p>
 */
public class RestaurantDetailsController {

    private final RestaurantService restaurantService;
    private final MenuService menuService;
    private final CartService cartService;
    private final SessionManager session;
    private final ContentRouter router;

    @FXML private Button backButton;
    @FXML private Button favouriteButton;
    @FXML private StackPane headerBanner;
    @FXML private Label headerGlyph;
    @FXML private Label nameLabel;
    @FXML private Label openBadge;
    @FXML private Label ratingPill;
    @FXML private Label descriptionLabel;
    @FXML private HBox metaRow;
    @FXML private VBox noticeBox;
    @FXML private Label noticeLabel;
    @FXML private HBox sectionChips;
    @FXML private VBox menuBox;
    @FXML private ScrollPane menuScroll;
    @FXML private StackPane statePane;

    private Restaurant restaurant;

    public RestaurantDetailsController(RestaurantService restaurantService,
                                       MenuService menuService, CartService cartService,
                                       SessionManager session, ContentRouter router) {
        this.restaurantService = restaurantService;
        this.menuService = menuService;
        this.cartService = cartService;
        this.session = session;
        this.router = router;
    }

    @FXML
    private void initialize() {
        backButton.setOnAction(event -> router.back());
        favouriteButton.setOnAction(event -> onToggleFavourite());
    }

    /** Called by the router immediately after loading, with the restaurant to display. */
    public void showRestaurant(long restaurantId) {
        this.restaurant = restaurantService.require(restaurantId);
        renderHeader();
        renderMenu();
    }

    // =========================================================================
    // Header
    // =========================================================================

    private void renderHeader() {
        headerBanner.setStyle("-fx-background-color: linear-gradient(to bottom right, "
                + restaurant.getBannerColor() + ", " + restaurant.getBannerColor()
                + "); -fx-background-radius: 14;");
        headerGlyph.setText(restaurant.getGlyph());

        nameLabel.setText(restaurant.getName());
        descriptionLabel.setText(restaurant.getDescription());

        openBadge.setText(restaurant.isOpen() ? "OPEN" : "CLOSED");
        openBadge.getStyleClass().setAll("badge", restaurant.isOpen()
                ? "badge-open" : "badge-closed");

        if (restaurant.getRatingCount() == 0) {
            ratingPill.setText("NEW");
        } else {
            ratingPill.setText(String.format("★ %.1f  (%d)",
                    restaurant.getRating(), restaurant.getRatingCount()));
        }

        metaRow.getChildren().setAll(
                meta("Delivery", MoneyUtil.format(restaurant.getDeliveryFee())),
                meta("Minimum order", MoneyUtil.format(restaurant.getMinimumOrder())),
                meta("Estimated time",
                        DateTimeUtil.minutesLabel(restaurant.getEstimatedMinutes())),
                meta("Area", restaurant.getLocationLabel()));

        updateFavouriteButton();
        updateNotice();
    }

    private static VBox meta(String label, String value) {
        VBox box = new VBox(1);
        box.getChildren().addAll(UiFactory.faint(label.toUpperCase()), boldValue(value));
        return box;
    }

    private static Label boldValue(String value) {
        Label label = new Label(value);
        label.getStyleClass().add("h4");
        return label;
    }

    private void updateFavouriteButton() {
        boolean favourite = session.requireCustomer().isFavourite(restaurant.getId());
        favouriteButton.setText(favourite ? "♥   Saved to favourites" : "♡   Add to favourites");
    }

    private void updateNotice() {
        boolean closed = !restaurant.isAcceptingOrders();
        noticeBox.setVisible(closed);
        noticeBox.setManaged(closed);
        if (closed) {
            noticeLabel.setText(restaurant.isApproved()
                    ? restaurant.getName() + " is closed right now, so you cannot add items to "
                    + "your cart. You can still browse the menu."
                    : restaurant.getName() + " is not currently available on FoodExpress.");
        }
    }

    // =========================================================================
    // Menu
    // =========================================================================

    private void renderMenu() {
        List<MenuSection> sections = menuService.customerMenu(restaurant.getId());

        menuBox.getChildren().clear();
        sectionChips.getChildren().clear();

        if (sections.isEmpty()) {
            statePane.setVisible(true);
            statePane.setManaged(true);
            menuScroll.setVisible(false);
            menuScroll.setManaged(false);
            statePane.getChildren().setAll(UiFactory.emptyState("📋", "No dishes available",
                    "This restaurant has not published any available items yet. "
                            + "Check back a little later."));
            return;
        }

        statePane.setVisible(false);
        statePane.setManaged(false);
        menuScroll.setVisible(true);
        menuScroll.setManaged(true);

        for (MenuSection section : sections) {
            menuBox.getChildren().add(sectionBlock(section));
            sectionChips.getChildren().add(sectionChip(section));
        }
    }

    private VBox sectionBlock(MenuSection section) {
        VBox block = new VBox(11);
        block.setId(sectionNodeId(section));

        HBox header = new HBox(9);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(section.category().getName());
        title.getStyleClass().add("section-title");
        header.getChildren().addAll(title,
                UiFactory.badge(section.itemCount() + " items", "badge-neutral"));

        FlowPane items = new FlowPane();
        items.setHgap(14);
        items.setVgap(14);
        for (MenuItem item : section.items()) {
            items.getChildren().add(UiFactory.menuItemCard(item, this::onAddToCart));
        }

        block.getChildren().addAll(header, items);
        return block;
    }

    private Label sectionChip(MenuSection section) {
        Label chip = new Label(section.category().getName());
        chip.getStyleClass().add("chip");
        chip.setOnMouseClicked(event -> scrollTo(sectionNodeId(section)));
        return chip;
    }

    private static String sectionNodeId(MenuSection section) {
        return "section-" + section.category().getId();
    }

    /** Scrolls the menu so the chosen category is at the top of the viewport. */
    private void scrollTo(String nodeId) {
        menuBox.getChildren().stream()
                .filter(node -> nodeId.equals(node.getId()))
                .findFirst()
                .ifPresent(node -> {
                    double contentHeight = menuBox.getBoundsInLocal().getHeight();
                    double viewportHeight = menuScroll.getViewportBounds().getHeight();
                    double scrollable = contentHeight - viewportHeight;
                    if (scrollable <= 0) {
                        menuScroll.setVvalue(0);
                        return;
                    }
                    menuScroll.setVvalue(node.getBoundsInParent().getMinY() / scrollable);
                });
    }

    // =========================================================================
    // Actions
    // =========================================================================

    private void onAddToCart(MenuItem item) {
        Customer customer = session.requireCustomer();
        try {
            cartService.addItem(customer.getId(), item.getId(), 1);
            AlertUtil.success("Added to your cart",
                    item.getName() + " has been added to your cart.");
        } catch (CartService.CrossRestaurantException conflict) {
            handleCrossRestaurant(customer, item, conflict);
        } catch (AppException e) {
            AlertUtil.error(e);
            // The menu may have changed underneath us; show the current state.
            renderMenu();
        }
    }

    /**
     * The cart already holds another restaurant's food. The specification requires a dialog
     * asking whether to clear it, so the decision stays with the customer.
     */
    private void handleCrossRestaurant(Customer customer, MenuItem item,
                                       CartService.CrossRestaurantException conflict) {
        Optional<Boolean> choice = AlertUtil.confirmChoice(
                "Start a new cart?",
                "Your cart currently holds food from " + conflict.getCurrentRestaurantName()
                        + ". A FoodExpress cart can only contain food from one restaurant.\n\n"
                        + "Clear it and start a new cart at " + conflict.getNewRestaurantName()
                        + "?",
                "Clear cart and add",
                "Keep my cart");

        if (choice.isPresent() && choice.get()) {
            try {
                cartService.clearAndAddItem(customer.getId(), item.getId(), 1);
                AlertUtil.success("New cart started",
                        "Your cart now holds " + item.getName() + " from "
                                + conflict.getNewRestaurantName() + ".");
            } catch (AppException e) {
                AlertUtil.error(e);
            }
        }
    }

    private void onToggleFavourite() {
        boolean nowFavourite = restaurantService.toggleFavourite(
                session.requireCustomer(), restaurant.getId());
        updateFavouriteButton();
        AlertUtil.info(nowFavourite ? "Added to favourites" : "Removed from favourites",
                nowFavourite
                        ? restaurant.getName() + " is now in your favourites."
                        : restaurant.getName() + " is no longer in your favourites.");
    }
}
