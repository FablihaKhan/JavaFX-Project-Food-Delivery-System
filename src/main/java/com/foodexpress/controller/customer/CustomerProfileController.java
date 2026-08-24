package com.foodexpress.controller.customer;

import java.util.Optional;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Address;
import com.foodexpress.model.Customer;
import com.foodexpress.service.AuthService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The customer's own details, password and saved addresses.
 *
 * <p>All three go through {@link AuthService}, which validates the fields and owns the rule
 * that a customer must keep at least one address.</p>
 */
public class CustomerProfileController {

    private final AuthService authService;
    private final SessionManager session;

    @FXML private Label avatarLabel;
    @FXML private Label emailLabel;
    @FXML private VBox messageBox;
    @FXML private Label messageLabel;
    @FXML private TextField nameField;
    @FXML private TextField phoneField;
    @FXML private Button saveProfileButton;
    @FXML private Button resetProfileButton;

    @FXML private VBox passwordMessageBox;
    @FXML private Label passwordMessageLabel;
    @FXML private PasswordField currentPasswordField;
    @FXML private PasswordField newPasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private Button changePasswordButton;

    @FXML private VBox addressesBox;
    @FXML private Button addAddressButton;

    public CustomerProfileController(AuthService authService, SessionManager session) {
        this.authService = authService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        saveProfileButton.setOnAction(event -> onSaveProfile());
        resetProfileButton.setOnAction(event -> loadProfile());
        changePasswordButton.setOnAction(event -> onChangePassword());
        addAddressButton.setOnAction(event -> onAddAddress());

        loadProfile();
        renderAddresses();
    }

    private Customer customer() {
        return session.requireCustomer();
    }

    private void loadProfile() {
        Customer customer = customer();

        avatarLabel.setText(customer.getInitials());
        emailLabel.setText(customer.getEmail());
        nameField.setText(customer.getFullName());
        phoneField.setText(customer.getPhone());

        hide(messageBox, messageLabel);
        hide(passwordMessageBox, passwordMessageLabel);
    }

    private void renderAddresses() {
        Customer customer = customer();
        addressesBox.getChildren().clear();

        if (customer.getAddresses().isEmpty()) {
            addressesBox.getChildren().add(UiFactory.emptyState("📍", "No saved addresses",
                    "Add one so you can check out without typing it every time."));
            return;
        }

        for (Address address : customer.getAddresses()) {
            addressesBox.getChildren().add(addressRow(customer, address));
        }
    }

    private HBox addressRow(Customer customer, Address address) {
        HBox row = new HBox(12);
        row.getStyleClass().add("card-flat");
        row.setAlignment(Pos.CENTER_LEFT);

        VBox details = new VBox(3);
        javafx.scene.layout.HBox.setHgrow(details, javafx.scene.layout.Priority.ALWAYS);

        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        Label label = new Label(address.getLabel());
        label.getStyleClass().add("h4");
        header.getChildren().add(label);

        boolean isDefault = customer.getDefaultAddressId() != null
                && customer.getDefaultAddressId() == address.getId();
        if (isDefault) {
            header.getChildren().add(UiFactory.badge("DEFAULT", "badge-brand"));
        }

        Label line = new Label(address.getFullAddress());
        line.getStyleClass().add("muted-text");
        line.setWrapText(true);

        details.getChildren().addAll(header, line,
                UiFactory.faint(address.getRecipientName() + "  ·  " + address.getPhone()
                        + (address.getDeliveryNote().isBlank() ? ""
                        : "  ·  " + address.getDeliveryNote())));

        row.getChildren().add(details);

        if (!isDefault) {
            Button makeDefault = new Button("Make default");
            makeDefault.getStyleClass().addAll("button", "btn-secondary", "btn-small");
            makeDefault.setOnAction(event -> act(() ->
                    authService.setDefaultAddress(address.getId())));
            row.getChildren().add(makeDefault);
        }

        Button remove = new Button("Remove");
        remove.getStyleClass().addAll("button", "btn-ghost", "btn-small");
        remove.setOnAction(event -> onRemoveAddress(address));
        row.getChildren().add(remove);

        return row;
    }

    // =========================================================================
    // Actions
    // =========================================================================

    private void act(Runnable operation) {
        try {
            operation.run();
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        renderAddresses();
    }

    private void onSaveProfile() {
        hide(messageBox, messageLabel);
        try {
            authService.updateProfile(nameField.getText(), phoneField.getText());
            AlertUtil.success("Profile saved", "Your details have been updated.");
            loadProfile();
        } catch (AppException e) {
            show(messageBox, messageLabel, e.getMessage());
        }
    }

    private void onChangePassword() {
        hide(passwordMessageBox, passwordMessageLabel);
        try {
            authService.changePassword(currentPasswordField.getText(),
                    newPasswordField.getText(), confirmPasswordField.getText());

            currentPasswordField.clear();
            newPasswordField.clear();
            confirmPasswordField.clear();

            AlertUtil.success("Password changed",
                    "Use your new password the next time you sign in. Because nothing is "
                            + "stored on disk, the original demo password returns when the "
                            + "application restarts.");
        } catch (AppException e) {
            show(passwordMessageBox, passwordMessageLabel, e.getMessage());
        }
    }

    /** Collects a new address one field at a time, so no extra dialog screen is needed. */
    private void onAddAddress() {
        Optional<String> label = AlertUtil.prompt("New address",
                "What should this address be called? For example Home or Office.", "Home");
        if (label.isEmpty()) {
            return;
        }

        Optional<String> line = AlertUtil.prompt("New address",
                "House and road, for example House 42, Road 9/A", "");
        if (line.isEmpty()) {
            return;
        }

        Optional<String> area = AlertUtil.prompt("New address",
                "Area, for example Dhanmondi", "");
        if (area.isEmpty()) {
            return;
        }

        Customer customer = customer();
        try {
            authService.addAddress(label.get(), customer.getFullName(), customer.getPhone(),
                    line.get(), area.get(), "Dhaka", "", customer.getAddresses().isEmpty());
            AlertUtil.success("Address added",
                    "You can now choose this address at checkout.");
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        renderAddresses();
    }

    private void onRemoveAddress(Address address) {
        boolean confirmed = AlertUtil.confirm("Remove this address?",
                "\"" + address.getLabel() + "\" will be removed from your account. Orders "
                        + "already placed keep their own copy of the address.",
                "Remove address");
        if (confirmed) {
            act(() -> authService.removeAddress(address.getId()));
        }
    }

    private static void show(VBox box, Label label, String message) {
        label.setText(message);
        box.setVisible(true);
        box.setManaged(true);
    }

    private static void hide(VBox box, Label label) {
        label.setText("");
        box.setVisible(false);
        box.setManaged(false);
    }
}
