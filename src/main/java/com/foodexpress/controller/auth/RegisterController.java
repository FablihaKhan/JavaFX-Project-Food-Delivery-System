package com.foodexpress.controller.auth;

import com.foodexpress.dto.RegistrationRequest;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Customer;
import com.foodexpress.service.AuthService;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

/**
 * Customer sign-up screen.
 *
 * <p>Gathers the form into a {@link RegistrationRequest} and hands it to {@link AuthService},
 * which owns every rule about what makes a valid account. On success the new customer is
 * already signed in, so the screen goes straight to their dashboard.</p>
 */
public class RegisterController {

    private final AuthService authService;
    private final Navigator navigator;

    @FXML private TextField nameField;
    @FXML private TextField phoneField;
    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField confirmField;
    @FXML private TextField addressField;
    @FXML private TextField areaField;
    @FXML private TextField cityField;
    @FXML private Button createButton;
    @FXML private Hyperlink backToLoginLink;
    @FXML private VBox errorBox;
    @FXML private Label errorLabel;

    public RegisterController(AuthService authService, Navigator navigator) {
        this.authService = authService;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        hideError();
        createButton.setOnAction(event -> onCreateAccount());
        backToLoginLink.setOnAction(event -> navigator.navigate(FxmlView.LOGIN));
    }

    private void onCreateAccount() {
        hideError();
        createButton.setDisable(true);
        try {
            RegistrationRequest request = new RegistrationRequest(
                    nameField.getText(),
                    emailField.getText(),
                    phoneField.getText(),
                    passwordField.getText(),
                    confirmField.getText(),
                    addressField.getText(),
                    areaField.getText(),
                    cityField.getText());

            Customer customer = authService.register(request);

            AlertUtil.success("Account created",
                    "Welcome to FoodExpress, " + customer.getFullName() + ". You are signed in "
                            + "and ready to order.\n\nRemember: this demo account exists only "
                            + "until the application is closed.");
            navigator.navigateToShell(FxmlView.APP_SHELL);
        } catch (AppException e) {
            showError(e.getMessage());
        } finally {
            createButton.setDisable(false);
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorBox.setVisible(true);
        errorBox.setManaged(true);
    }

    private void hideError() {
        errorLabel.setText("");
        errorBox.setVisible(false);
        errorBox.setManaged(false);
    }
}
