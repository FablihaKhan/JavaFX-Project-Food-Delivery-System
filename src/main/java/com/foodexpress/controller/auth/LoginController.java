package com.foodexpress.controller.auth;

import com.foodexpress.exception.AppException;
import com.foodexpress.model.User;
import com.foodexpress.service.AuthService;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Sign-in screen.
 *
 * <p>Collects credentials, hands them to {@link AuthService} for verification, and routes the
 * user to the dashboard for their role. No credential checking happens here.</p>
 */
public class LoginController {

    private static final Logger log = LoggerFactory.getLogger(LoginController.class);

    private final AuthService authService;
    private final Navigator navigator;

    @FXML private TextField emailField;
    @FXML private PasswordField passwordField;
    @FXML private CheckBox showPasswordCheck;
    @FXML private Button signInButton;
    @FXML private Hyperlink registerLink;
    @FXML private Hyperlink demoAccountsLink;
    @FXML private VBox errorBox;
    @FXML private Label errorLabel;
    @FXML private VBox demoCustomer;
    @FXML private VBox demoManager;
    @FXML private VBox demoRider;
    @FXML private VBox demoAdmin;

    /** Mirrors the password field so "show password" can reveal the text. */
    private TextField revealedPasswordField;

    public LoginController(AuthService authService, Navigator navigator) {
        this.authService = authService;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        hideError();
        setUpPasswordReveal();

        signInButton.setOnAction(event -> onSignIn());
        registerLink.setOnAction(event -> navigator.navigate(FxmlView.REGISTER));
        demoAccountsLink.setOnAction(event -> onShowDemoAccounts());

        demoCustomer.setOnMouseClicked(e -> fill("customer@foodexpress.com", "customer123"));
        demoManager.setOnMouseClicked(e -> fill("manager@foodexpress.com", "manager123"));
        demoRider.setOnMouseClicked(e -> fill("rider@foodexpress.com", "rider123"));
        demoAdmin.setOnMouseClicked(e -> fill("admin@foodexpress.com", "admin123"));

        emailField.textProperty().addListener((obs, old, value) -> hideError());
        passwordField.textProperty().addListener((obs, old, value) -> hideError());
    }

    /** Replaces the password field with a plain text field while "show password" is ticked. */
    private void setUpPasswordReveal() {
        revealedPasswordField = new TextField();
        revealedPasswordField.getStyleClass().add("text-field");
        revealedPasswordField.setPromptText(passwordField.getPromptText());
        revealedPasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        revealedPasswordField.setManaged(false);
        revealedPasswordField.setVisible(false);

        VBox parent = (VBox) passwordField.getParent();
        parent.getChildren().add(revealedPasswordField);

        showPasswordCheck.selectedProperty().addListener((obs, was, shown) -> {
            passwordField.setManaged(!shown);
            passwordField.setVisible(!shown);
            revealedPasswordField.setManaged(shown);
            revealedPasswordField.setVisible(shown);
        });
    }

    private void onSignIn() {
        hideError();
        signInButton.setDisable(true);
        try {
            User user = authService.login(emailField.getText(), passwordField.getText());
            log.debug("Routing {} to the {} dashboard", user.getEmail(), user.getRole());
            navigator.navigateToShell(FxmlView.APP_SHELL);
        } catch (AppException e) {
            showError(e.getMessage());
            passwordField.requestFocus();
            passwordField.selectAll();
        } finally {
            signInButton.setDisable(false);
        }
    }

    private void onShowDemoAccounts() {
        AlertUtil.info("Demo accounts",
                """
                Customer            customer@foodexpress.com / customer123
                Restaurant manager  manager@foodexpress.com / manager123
                Rider               rider@foodexpress.com / rider123
                Admin               admin@foodexpress.com / admin123

                Click any card on this screen to fill the form automatically.""");
    }

    private void fill(String email, String password) {
        emailField.setText(email);
        passwordField.setText(password);
        hideError();
        signInButton.requestFocus();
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

    /** Pre-fills the email, used after registration redirects back to sign-in. */
    public void prefill(String email) {
        if (email != null) {
            emailField.setText(email);
        }
    }
}
