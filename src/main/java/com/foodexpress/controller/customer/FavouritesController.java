package com.foodexpress.controller.customer;

import java.util.List;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.model.Customer;
import com.foodexpress.model.Restaurant;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.FxmlView;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;

/**
 * The restaurants a customer has saved.
 *
 * <p>Uses the same card as the browse screen so a favourite looks identical wherever it
 * appears, and removing one here updates the list immediately.</p>
 */
public class FavouritesController {

    private final RestaurantService restaurantService;
    private final SessionManager session;
    private final ContentRouter router;

    @FXML private FlowPane restaurantGrid;
    @FXML private ScrollPane resultScroll;
    @FXML private StackPane statePane;
    @FXML private Label countLabel;

    public FavouritesController(RestaurantService restaurantService, SessionManager session,
                                ContentRouter router) {
        this.restaurantService = restaurantService;
        this.session = session;
        this.router = router;
    }

    @FXML
    private void initialize() {
        render();
    }

    private void render() {
        Customer customer = session.requireCustomer();
        List<Restaurant> favourites = restaurantService.favouritesOf(customer);

        restaurantGrid.getChildren().clear();
        for (Restaurant restaurant : favourites) {
            restaurantGrid.getChildren().add(UiFactory.restaurantCard(
                    restaurant, true, this::openRestaurant, this::removeFavourite));
        }

        countLabel.setText(favourites.size() == 1 ? "1 restaurant"
                : favourites.size() + " restaurants");

        boolean empty = favourites.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        resultScroll.setVisible(!empty);
        resultScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyState("♡", "No favourites yet",
                    "Tap the heart on any restaurant card while browsing to save it here."));
        }
    }

    private void openRestaurant(Restaurant restaurant) {
        router.push(FxmlView.CUSTOMER_RESTAURANT_DETAILS,
                restaurant.getName(),
                restaurant.getCuisineCategory() + " · " + restaurant.getLocationLabel(),
                (RestaurantDetailsController controller) ->
                        controller.showRestaurant(restaurant.getId()));
    }

    private void removeFavourite(Restaurant restaurant) {
        restaurantService.toggleFavourite(session.requireCustomer(), restaurant.getId());
        render();
    }
}
