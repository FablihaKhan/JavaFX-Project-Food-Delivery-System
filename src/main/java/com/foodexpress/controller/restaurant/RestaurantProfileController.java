package com.foodexpress.controller.restaurant;

import java.math.BigDecimal;

import com.foodexpress.exception.AppException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.Restaurant;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * The manager's editable view of their own restaurant.
 *
 * <p>Saving goes through {@link RestaurantService#updateProfile}, which re-checks ownership and
 * validates every field. Customers see the change immediately.</p>
 */
public class RestaurantProfileController {

    private final RestaurantService restaurantService;
    private final SessionManager session;

    @FXML private Label statusBadge;
    @FXML private Button toggleOpenButton;
    @FXML private VBox messageBox;
    @FXML private Label messageLabel;
    @FXML private TextField nameField;
    @FXML private TextField categoryField;
    @FXML private TextArea descriptionArea;
    @FXML private TextField areaField;
    @FXML private TextField phoneField;
    @FXML private TextField deliveryFeeField;
    @FXML private TextField minimumOrderField;
    @FXML private Spinner<Integer> prepSpinner;
    @FXML private Spinner<Integer> deliverySpinner;
    @FXML private Label estimateLabel;
    @FXML private Button saveButton;
    @FXML private Button resetButton;

    private Restaurant restaurant;

    public RestaurantProfileController(RestaurantService restaurantService,
                                       SessionManager session) {
        this.restaurantService = restaurantService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        restaurant = restaurantService.requireForManager(session.requireManager().getId());

        prepSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                1, 180, restaurant.getPreparationMinutes()));
        deliverySpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                1, 180, restaurant.getDeliveryMinutes()));

        prepSpinner.valueProperty().addListener((obs, old, value) -> updateEstimate());
        deliverySpinner.valueProperty().addListener((obs, old, value) -> updateEstimate());

        saveButton.setOnAction(event -> onSave());
        resetButton.setOnAction(event -> loadFields());
        toggleOpenButton.setOnAction(event -> onToggleOpen());

        loadFields();
    }

    private void loadFields() {
        hideMessage();

        nameField.setText(restaurant.getName());
        categoryField.setText(restaurant.getCuisineCategory());
        descriptionArea.setText(restaurant.getDescription());
        areaField.setText(restaurant.getArea());
        phoneField.setText(restaurant.getPhone());
        deliveryFeeField.setText(MoneyUtil.formatPlain(restaurant.getDeliveryFee())
                .replace(",", ""));
        minimumOrderField.setText(MoneyUtil.formatPlain(restaurant.getMinimumOrder())
                .replace(",", ""));
        prepSpinner.getValueFactory().setValue(restaurant.getPreparationMinutes());
        deliverySpinner.getValueFactory().setValue(restaurant.getDeliveryMinutes());

        renderStatus();
        updateEstimate();
    }

    private void renderStatus() {
        statusBadge.setText(restaurant.isOpen() ? "OPEN" : "CLOSED");
        statusBadge.getStyleClass().setAll("badge",
                restaurant.isOpen() ? "badge-open" : "badge-closed");
        toggleOpenButton.setText(restaurant.isOpen() ? "Close restaurant" : "Open restaurant");
    }

    private void updateEstimate() {
        int total = prepSpinner.getValue() + deliverySpinner.getValue();
        estimateLabel.setText("Customers will see an estimated delivery time of "
                + DateTimeUtil.minutesLabel(total) + ".");
    }

    // =========================================================================
    // Actions
    // =========================================================================

    private void onSave() {
        hideMessage();
        try {
            restaurantService.updateProfile(session.requireManager(), restaurant.getId(),
                    nameField.getText(), descriptionArea.getText(), categoryField.getText(),
                    areaField.getText(), phoneField.getText(),
                    parseAmount(deliveryFeeField.getText(), "Delivery fee"),
                    parseAmount(minimumOrderField.getText(), "Minimum order"),
                    prepSpinner.getValue(), deliverySpinner.getValue());

            AlertUtil.success("Profile saved",
                    "Your restaurant details have been updated. Customers browsing right now "
                            + "see the change immediately.");
            loadFields();
        } catch (AppException e) {
            showMessage(e.getMessage());
        }
    }

    private void onToggleOpen() {
        boolean opening = !restaurant.isOpen();
        if (!opening) {
            boolean confirmed = AlertUtil.confirm("Close the restaurant?",
                    "While closed, customers cannot add your food to a cart or place an order.",
                    "Close restaurant");
            if (!confirmed) {
                return;
            }
        }
        restaurantService.setOpen(session.requireManager(), restaurant.getId(), opening);
        renderStatus();
    }

    private static BigDecimal parseAmount(String text, String fieldName) {
        if (text == null || text.isBlank()) {
            throw new ValidationException(fieldName + " is required.");
        }
        try {
            return MoneyUtil.of(text.trim().replace(",", "").replace("BDT", "").trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(
                    fieldName + " must be a number, for example 60 or 60.00.");
        }
    }

    private void showMessage(String message) {
        messageLabel.setText(message);
        messageBox.setVisible(true);
        messageBox.setManaged(true);
    }

    private void hideMessage() {
        messageLabel.setText("");
        messageBox.setVisible(false);
        messageBox.setManaged(false);
    }
}
