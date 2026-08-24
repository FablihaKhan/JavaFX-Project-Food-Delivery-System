package com.foodexpress.controller.admin;

import java.util.ArrayList;
import java.util.List;

import com.foodexpress.controller.common.TableFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.User;
import com.foodexpress.model.enums.Role;
import com.foodexpress.service.AdminService;
import com.foodexpress.util.AlertUtil;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;

/**
 * The admin's account list, with blocking and unblocking.
 *
 * <p>A blocked account cannot sign in, which {@code AuthService} enforces. This screen only
 * asks {@link AdminService} to flip the flag.</p>
 */
public class UserManagementController {

    private final AdminService adminService;

    @FXML private TextField searchField;
    @FXML private HBox roleChips;
    @FXML private Label countLabel;
    @FXML private TableView<User> table;
    @FXML private TableColumn<User, String> nameColumn;
    @FXML private TableColumn<User, String> emailColumn;
    @FXML private TableColumn<User, String> roleColumn;
    @FXML private TableColumn<User, String> phoneColumn;
    @FXML private TableColumn<User, String> statusColumn;
    @FXML private TableColumn<User, Void> actionColumn;

    private final ObservableList<User> rows = FXCollections.observableArrayList();
    private Role roleFilter;

    public UserManagementController(AdminService adminService) {
        this.adminService = adminService;
    }

    @FXML
    private void initialize() {
        TableFactory.text(nameColumn, User::getFullName);
        TableFactory.text(emailColumn, User::getEmail);
        TableFactory.text(roleColumn, user -> user.getRole().getLabel());
        TableFactory.text(phoneColumn, User::getPhone);
        TableFactory.badge(statusColumn,
                user -> user.getStatus().getLabel().toUpperCase(),
                user -> user.isBlocked() ? "badge-danger" : "badge-success");
        TableFactory.actions(actionColumn, this::actionsFor);

        table.setItems(rows);
        table.setPlaceholder(TableFactory.emptyPlaceholder("No accounts match",
                "Try a different search term or role filter."));

        searchField.textProperty().addListener((obs, old, value) -> render());

        renderChips();
        render();
    }

    private void renderChips() {
        roleChips.getChildren().clear();

        Label all = new Label("All roles");
        all.getStyleClass().add("chip");
        if (roleFilter == null) {
            all.getStyleClass().add("selected");
        }
        all.setOnMouseClicked(event -> {
            roleFilter = null;
            renderChips();
            render();
        });
        roleChips.getChildren().add(all);

        for (Role role : Role.values()) {
            Label chip = new Label(role.getLabel());
            chip.getStyleClass().add("chip");
            if (roleFilter == role) {
                chip.getStyleClass().add("selected");
            }
            chip.setOnMouseClicked(event -> {
                roleFilter = role;
                renderChips();
                render();
            });
            roleChips.getChildren().add(chip);
        }
    }

    private void render() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim()
                .toLowerCase();

        List<User> filtered = adminService.allUsers().stream()
                .filter(user -> roleFilter == null || user.getRole() == roleFilter)
                .filter(user -> query.isEmpty()
                        || user.getFullName().toLowerCase().contains(query)
                        || user.getEmail().toLowerCase().contains(query))
                .toList();

        rows.setAll(filtered);
        countLabel.setText(filtered.size() == 1 ? "1 account" : filtered.size() + " accounts");
    }

    private List<Button> actionsFor(User user) {
        List<Button> buttons = new ArrayList<>();
        buttons.add(TableFactory.button(
                user.isBlocked() ? "Unblock" : "Block",
                user.isBlocked() ? "btn-success" : "btn-danger",
                () -> onToggleBlocked(user)));
        return buttons;
    }

    private void onToggleBlocked(User user) {
        boolean blocking = !user.isBlocked();

        if (blocking) {
            boolean confirmed = AlertUtil.confirm("Block this account?",
                    user.getFullName() + " (" + user.getEmail() + ") will no longer be able to "
                            + "sign in. You can unblock the account at any time.",
                    "Block account");
            if (!confirmed) {
                return;
            }
        }

        try {
            adminService.setBlocked(user.getId(), blocking);
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        render();
    }
}
