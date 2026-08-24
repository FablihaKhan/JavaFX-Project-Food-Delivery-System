package com.foodexpress.controller.common;

import java.util.List;
import java.util.function.Function;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.HBox;

/**
 * Column builders for the management tables.
 *
 * <p>JavaFX needs a cell value factory per column and a cell factory for anything that is not
 * plain text. Collecting that boilerplate here keeps the admin controllers about behaviour.</p>
 */
public final class TableFactory {

    private TableFactory() {
    }

    /** A plain text column, read from the row with a function. */
    public static <T> void text(TableColumn<T, String> column, Function<T, String> reader) {
        column.setCellValueFactory(cell ->
                new SimpleStringProperty(reader.apply(cell.getValue())));
    }

    /**
     * A column whose cells are coloured badges.
     *
     * @param label      the badge text for a row
     * @param styleClass the badge style class for a row, e.g. {@code "badge-success"}
     */
    public static <T> void badge(TableColumn<T, String> column, Function<T, String> label,
                                 Function<T, String> styleClass) {
        column.setCellValueFactory(cell ->
                new SimpleStringProperty(label.apply(cell.getValue())));

        column.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                T row = getTableRow().getItem();
                setText(null);
                setGraphic(UiFactory.badge(value, styleClass.apply(row)));
            }
        });
    }

    /**
     * A column of action buttons built per row.
     *
     * @param buttons produces the buttons for a row; an empty list renders nothing
     */
    public static <T> void actions(TableColumn<T, Void> column,
                                   Function<T, List<Button>> buttons) {
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(Void value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null);
                    return;
                }
                T row = getTableRow().getItem();
                List<Button> rowButtons = buttons.apply(row);
                if (rowButtons.isEmpty()) {
                    setGraphic(null);
                    return;
                }
                HBox box = new HBox(6);
                box.setAlignment(Pos.CENTER_LEFT);
                box.getChildren().addAll(rowButtons);
                setGraphic(box);
            }
        });
    }

    /** A small table action button. */
    public static Button button(String text, String styleClass, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().addAll("button", styleClass, "btn-small");
        button.setOnAction(event -> action.run());
        return button;
    }

    /** The placeholder shown when a table has no rows. */
    public static Node emptyPlaceholder(String title, String message) {
        return UiFactory.emptyState("📭", title, message);
    }

    /** A right-aligned text column, used for money and counts. */
    public static <T> void numeric(TableColumn<T, String> column, Function<T, String> reader) {
        text(column, reader);
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override
            protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                setAlignment(Pos.CENTER_RIGHT);
            }
        });
    }

    /** A muted secondary line under a table cell's main text. */
    public static Label subLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("faint-text");
        return label;
    }
}
