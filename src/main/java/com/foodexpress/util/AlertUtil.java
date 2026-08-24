package com.foodexpress.util;

import java.util.Optional;

import com.foodexpress.exception.AppException;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.Region;

/**
 * Thin wrapper over the JavaFX dialogs so every message in the application looks the same and
 * picks up the FoodExpress stylesheets.
 */
public final class AlertUtil {

    private static final String DIALOG_STYLE_CLASS = "fx-dialog";

    private AlertUtil() {
    }

    public static void info(String header, String message) {
        show(Alert.AlertType.INFORMATION, "FoodExpress", header, message);
    }

    public static void success(String header, String message) {
        Alert alert = build(Alert.AlertType.INFORMATION, "FoodExpress", header, message);
        alert.getDialogPane().getStyleClass().add("dialog-success");
        alert.showAndWait();
    }

    public static void warn(String header, String message) {
        show(Alert.AlertType.WARNING, "FoodExpress", header, message);
    }

    public static void error(String header, String message) {
        show(Alert.AlertType.ERROR, "FoodExpress", header, message);
    }

    /**
     * Renders an application exception. Business and validation problems are shown as
     * warnings because they are expected outcomes, not faults.
     */
    public static void error(AppException e) {
        switch (e.getClass().getSimpleName()) {
            case "ValidationException", "BusinessRuleException" ->
                    warn("Action not allowed", e.getMessage());
            case "AuthException" -> warn("Sign-in problem", e.getMessage());
            default -> error("Something went wrong", e.getMessage());
        }
    }

    /** Shows an unexpected failure together with its stack trace in an expandable pane. */
    public static void unexpected(Throwable t) {
        Alert alert = build(Alert.AlertType.ERROR, "FoodExpress", "Unexpected error",
                t.getMessage() == null ? t.toString() : t.getMessage());

        StringBuilder trace = new StringBuilder();
        for (StackTraceElement element : t.getStackTrace()) {
            trace.append(element).append(System.lineSeparator());
        }
        TextArea area = new TextArea(trace.toString());
        area.setEditable(false);
        area.setWrapText(false);
        area.setMaxWidth(Double.MAX_VALUE);
        area.setMaxHeight(Double.MAX_VALUE);

        alert.getDialogPane().setExpandableContent(area);
        alert.getDialogPane().setExpanded(false);
        alert.showAndWait();
    }

    /**
     * Asks the user to confirm a destructive action.
     *
     * @return {@code true} when the user chose the confirming button
     */
    public static boolean confirm(String header, String message, String confirmLabel) {
        ButtonType yes = new ButtonType(confirmLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType no = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert = build(Alert.AlertType.CONFIRMATION, "FoodExpress", header, message);
        alert.getButtonTypes().setAll(yes, no);
        alert.getDialogPane().getStyleClass().add("dialog-confirm");

        Optional<ButtonType> choice = alert.showAndWait();
        return choice.isPresent() && choice.get() == yes;
    }

    public static boolean confirm(String header, String message) {
        return confirm(header, message, "Confirm");
    }

    /**
     * Confirmation with three outcomes, used by the cross-restaurant cart dialog:
     * clear the cart, keep the cart, or dismiss.
     */
    public static Optional<Boolean> confirmChoice(String header, String message,
                                                  String primaryLabel, String secondaryLabel) {
        ButtonType primary = new ButtonType(primaryLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType secondary = new ButtonType(secondaryLabel, ButtonBar.ButtonData.NO);
        ButtonType cancel = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);

        Alert alert = build(Alert.AlertType.CONFIRMATION, "FoodExpress", header, message);
        alert.getButtonTypes().setAll(primary, secondary, cancel);

        Optional<ButtonType> choice = alert.showAndWait();
        if (choice.isEmpty() || choice.get() == cancel) {
            return Optional.empty();
        }
        return Optional.of(choice.get() == primary);
    }

    /** Prompts for a single line of text, e.g. an order rejection reason. */
    public static Optional<String> prompt(String header, String message, String initialValue) {
        TextInputDialog dialog = new TextInputDialog(initialValue == null ? "" : initialValue);
        dialog.setTitle("FoodExpress");
        dialog.setHeaderText(header);
        dialog.setContentText(message);
        styleDialogPane(dialog.getDialogPane());
        return dialog.showAndWait().map(String::trim).filter(s -> !s.isEmpty());
    }

    private static void show(Alert.AlertType type, String title, String header, String message) {
        build(type, title, header, message).showAndWait();
    }

    private static Alert build(Alert.AlertType type, String title, String header, String message) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(header);

        Label content = new Label(message == null ? "" : message);
        content.setWrapText(true);
        content.setMaxWidth(420);
        alert.getDialogPane().setContent(content);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);

        styleDialogPane(alert.getDialogPane());
        return alert;
    }

    private static void styleDialogPane(javafx.scene.control.DialogPane pane) {
        pane.getStyleClass().add(DIALOG_STYLE_CLASS);
        addStylesheet(pane, "/com/foodexpress/css/app.css");
        addStylesheet(pane, "/com/foodexpress/css/components.css");
    }

    private static void addStylesheet(javafx.scene.control.DialogPane pane, String path) {
        var url = AlertUtil.class.getResource(path);
        if (url == null) {
            return;
        }
        String external = url.toExternalForm();
        if (!pane.getStylesheets().contains(external)) {
            pane.getStylesheets().add(external);
        }
    }
}
