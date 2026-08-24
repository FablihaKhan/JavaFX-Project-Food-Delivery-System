package com.foodexpress.controller.restaurant;

import java.math.BigDecimal;
import java.util.List;

import com.foodexpress.exception.AppException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.service.MenuService;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

/**
 * The add / edit dialog for a menu item.
 *
 * <p>Used for both operations: {@link #prepare} decides which by whether it is handed an
 * existing item. All validation belongs to {@link MenuService}; this screen collects the
 * fields and shows whatever the service objects to.</p>
 */
public class MenuItemDialogController implements Navigator.DialogAware {

    /** A small palette so a manager can pick an icon without typing an emoji. */
    private static final String[] GLYPHS =
            {"🍽", "🍛", "🍚", "🍗", "🍖", "🍢", "🥘", "🍲", "🍔", "🍟", "🍕", "🍝",
             "🥗", "🥪", "🌯", "🍰", "🍫", "☕", "🥤", "🥛"};

    private final MenuService menuService;

    @FXML private Label titleLabel;
    @FXML private VBox errorBox;
    @FXML private Label errorLabel;
    @FXML private TextField nameField;
    @FXML private TextArea descriptionArea;
    @FXML private ComboBox<MenuCategory> categoryCombo;
    @FXML private TextField priceField;
    @FXML private HBox glyphChips;
    @FXML private CheckBox availableCheck;
    @FXML private CheckBox vegetarianCheck;
    @FXML private CheckBox spicyCheck;
    @FXML private Button saveButton;
    @FXML private Button cancelButton;

    private Stage dialogStage;
    private long restaurantId;
    private MenuItem editing;
    private String selectedGlyph = GLYPHS[0];
    private boolean saved;

    public MenuItemDialogController(MenuService menuService) {
        this.menuService = menuService;
    }

    @Override
    public void setDialogStage(Stage stage) {
        this.dialogStage = stage;
    }

    @FXML
    private void initialize() {
        hideError();

        categoryCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(MenuCategory category) {
                return category == null ? "" : category.getName();
            }

            @Override
            public MenuCategory fromString(String text) {
                return null;
            }
        });

        saveButton.setOnAction(event -> onSave());
        cancelButton.setOnAction(event -> close());
    }

    /**
     * Configures the dialog before it is shown.
     *
     * @param existing the item being edited, or {@code null} to add a new one
     */
    public void prepare(long restaurantId, MenuItem existing) {
        this.restaurantId = restaurantId;
        this.editing = existing;

        List<MenuCategory> categories = menuService.categoriesOf(restaurantId);
        categoryCombo.getItems().setAll(categories);

        titleLabel.setText(existing == null ? "Add menu item" : "Edit menu item");
        saveButton.setText(existing == null ? "Add item" : "Save changes");

        if (existing == null) {
            availableCheck.setSelected(true);
            if (!categories.isEmpty()) {
                categoryCombo.getSelectionModel().select(0);
            }
        } else {
            nameField.setText(existing.getName());
            descriptionArea.setText(existing.getDescription());
            priceField.setText(MoneyUtil.formatPlain(existing.getPrice()).replace(",", ""));
            availableCheck.setSelected(existing.isAvailable());
            vegetarianCheck.setSelected(existing.isVegetarian());
            spicyCheck.setSelected(existing.isSpicy());
            selectedGlyph = existing.getGlyph();
            categories.stream()
                    .filter(category -> category.getId() == existing.getCategoryId())
                    .findFirst()
                    .ifPresent(category -> categoryCombo.getSelectionModel().select(category));
        }

        renderGlyphs();
    }

    private void renderGlyphs() {
        glyphChips.getChildren().clear();
        for (String glyph : GLYPHS) {
            Label chip = new Label(glyph);
            chip.getStyleClass().add("chip");
            if (glyph.equals(selectedGlyph)) {
                chip.getStyleClass().add("selected");
            }
            chip.setOnMouseClicked(event -> {
                selectedGlyph = glyph;
                renderGlyphs();
            });
            glyphChips.getChildren().add(chip);
        }
    }

    private void onSave() {
        hideError();
        try {
            MenuCategory category = categoryCombo.getSelectionModel().getSelectedItem();
            if (category == null) {
                throw new ValidationException("Choose a category for this item.");
            }

            BigDecimal price = parsePrice(priceField.getText());

            if (editing == null) {
                menuService.addItem(restaurantId, category.getId(), nameField.getText(),
                        descriptionArea.getText(), price, selectedGlyph,
                        vegetarianCheck.isSelected(), spicyCheck.isSelected(),
                        availableCheck.isSelected());
            } else {
                menuService.updateItem(restaurantId, editing.getId(), category.getId(),
                        nameField.getText(), descriptionArea.getText(), price, selectedGlyph,
                        vegetarianCheck.isSelected(), spicyCheck.isSelected(),
                        availableCheck.isSelected());
            }

            saved = true;
            close();
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    /** Accepts "420", "420.50" and "1,250" alike, rejecting anything else clearly. */
    private static BigDecimal parsePrice(String text) {
        if (text == null || text.isBlank()) {
            throw new ValidationException("Enter a price for this item.");
        }
        try {
            return MoneyUtil.of(text.trim().replace(",", "").replace("BDT", "").trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Enter the price as a number, for example 420 or 420.50.");
        }
    }

    /** Whether the dialog closed by saving rather than by cancelling. */
    public boolean isSaved() {
        return saved;
    }

    private void close() {
        if (dialogStage != null) {
            dialogStage.close();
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
