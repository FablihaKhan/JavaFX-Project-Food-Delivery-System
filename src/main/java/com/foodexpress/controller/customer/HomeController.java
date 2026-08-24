package com.foodexpress.controller.customer;

import java.util.List;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.model.Customer;
import com.foodexpress.model.Restaurant;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.service.RestaurantService.BrowseFilter;
import com.foodexpress.service.RestaurantService.SortOption;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.FxmlView;

import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;

/**
 * The customer's restaurant browser: search, category chips, filters and sorting.
 *
 * <p>Every restaurant shown comes from {@link RestaurantService}; the controller creates no
 * data of its own and does no filtering itself. It reads the filter widgets, hands their state
 * to the service as a {@link BrowseFilter}, and renders whatever comes back.</p>
 */
public class HomeController {

    private final RestaurantService restaurantService;
    private final SessionManager session;
    private final ContentRouter router;

    @FXML private TextField searchField;
    @FXML private ComboBox<SortOption> sortCombo;
    @FXML private CheckBox openOnlyCheck;
    @FXML private CheckBox favouritesOnlyCheck;
    @FXML private HBox categoryChips;
    @FXML private FlowPane restaurantGrid;
    @FXML private ScrollPane resultScroll;
    @FXML private StackPane statePane;
    @FXML private Label resultCountLabel;

    private BrowseFilter filter = BrowseFilter.defaults();

    public HomeController(RestaurantService restaurantService, SessionManager session,
                          ContentRouter router) {
        this.restaurantService = restaurantService;
        this.session = session;
        this.router = router;
    }

    @FXML
    private void initialize() {
        sortCombo.getItems().setAll(SortOption.values());
        sortCombo.getSelectionModel().select(SortOption.RECOMMENDED);

        searchField.textProperty().addListener((obs, old, value) -> {
            filter = filter.withQuery(value);
            render();
        });
        sortCombo.valueProperty().addListener((obs, old, value) -> {
            filter = filter.withSort(value);
            render();
        });
        openOnlyCheck.selectedProperty().addListener((obs, old, value) -> {
            filter = filter.withOpenOnly(value);
            render();
        });
        favouritesOnlyCheck.selectedProperty().addListener((obs, old, value) -> {
            filter = filter.withFavouritesOnly(value);
            render();
        });

        buildCategoryChips();
        render();
    }

    /** Applies a filter from outside, used by the favourites screen. */
    public void showFavouritesOnly() {
        favouritesOnlyCheck.setSelected(true);
    }

    private void buildCategoryChips() {
        categoryChips.getChildren().clear();
        for (String category : restaurantService.browsableCategories()) {
            Label chip = new Label(category);
            chip.getStyleClass().add("chip");
            if (isSelectedCategory(category)) {
                chip.getStyleClass().add("selected");
            }
            chip.setOnMouseClicked(event -> {
                filter = filter.withCategory(
                        RestaurantService.ALL_CATEGORIES.equals(category) ? null : category);
                buildCategoryChips();
                render();
            });
            categoryChips.getChildren().add(chip);
        }
    }

    private boolean isSelectedCategory(String category) {
        if (filter.category() == null) {
            return RestaurantService.ALL_CATEGORIES.equals(category);
        }
        return filter.category().equals(category);
    }

    private void render() {
        Customer customer = session.requireCustomer();
        List<Restaurant> results = restaurantService.browse(filter, customer);

        restaurantGrid.getChildren().clear();
        for (Restaurant restaurant : results) {
            restaurantGrid.getChildren().add(UiFactory.restaurantCard(
                    restaurant,
                    customer.isFavourite(restaurant.getId()),
                    this::openRestaurant,
                    this::toggleFavourite));
        }

        resultCountLabel.setText(results.size() == 1
                ? "1 restaurant"
                : results.size() + " restaurants");

        showEmptyStateIfNeeded(results.isEmpty());
    }

    private void showEmptyStateIfNeeded(boolean empty) {
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        resultScroll.setVisible(!empty);
        resultScroll.setManaged(!empty);

        if (!empty) {
            return;
        }
        statePane.getChildren().setAll(UiFactory.emptyStateWithAction(
                "🔍",
                "No restaurants match your filters",
                filter.favouritesOnly()
                        ? "You have not added any favourites that match these filters yet."
                        : "Try a different search term, or clear the filters to see everything.",
                "Clear filters",
                this::clearFilters));
    }

    private void clearFilters() {
        filter = BrowseFilter.defaults();
        searchField.setText("");
        openOnlyCheck.setSelected(false);
        favouritesOnlyCheck.setSelected(false);
        sortCombo.getSelectionModel().select(SortOption.RECOMMENDED);
        buildCategoryChips();
        render();
    }

    private void openRestaurant(Restaurant restaurant) {
        router.push(FxmlView.CUSTOMER_RESTAURANT_DETAILS,
                restaurant.getName(),
                restaurant.getCuisineCategory() + " · " + restaurant.getLocationLabel(),
                (RestaurantDetailsController controller) ->
                        controller.showRestaurant(restaurant.getId()));
    }

    private void toggleFavourite(Restaurant restaurant) {
        restaurantService.toggleFavourite(session.requireCustomer(), restaurant.getId());
        render();
    }
}
