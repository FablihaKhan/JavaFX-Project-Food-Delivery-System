package com.foodexpress.controller.restaurant;

import java.util.List;
import java.util.Optional;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.MenuCategory;
import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.service.MenuService;
import com.foodexpress.service.MenuService.MenuSection;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Adding, editing, removing and switching menu items on and off.
 *
 * <p>Every change goes through {@link MenuService}, which checks the item belongs to this
 * manager's restaurant. Changes are visible to customers immediately, because both screens
 * read the same repository.</p>
 */
public class MenuManagementController {

    private final RestaurantService restaurantService;
    private final MenuService menuService;
    private final SessionManager session;
    private final Navigator navigator;

    @FXML private Label summaryLabel;
    @FXML private Button addCategoryButton;
    @FXML private Button addItemButton;
    @FXML private VBox sectionsBox;
    @FXML private ScrollPane listScroll;
    @FXML private StackPane statePane;

    private Restaurant restaurant;

    public MenuManagementController(RestaurantService restaurantService, MenuService menuService,
                                    SessionManager session, Navigator navigator) {
        this.restaurantService = restaurantService;
        this.menuService = menuService;
        this.session = session;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        restaurant = restaurantService.requireForManager(session.requireManager().getId());

        addCategoryButton.setOnAction(event -> onAddCategory());
        addItemButton.setOnAction(event -> onAddItem());

        render();
    }

    private void render() {
        List<MenuSection> sections = menuService.managerMenu(restaurant.getId());
        List<MenuItem> allItems = menuService.itemsOf(restaurant.getId());
        long available = allItems.stream().filter(MenuItem::isAvailable).count();

        summaryLabel.setText(sections.size() + " categories  ·  " + allItems.size()
                + " items  ·  " + available + " available");

        sectionsBox.getChildren().clear();
        sections.forEach(section -> sectionsBox.getChildren().add(sectionBlock(section)));

        boolean empty = sections.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        listScroll.setVisible(!empty);
        listScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyStateWithAction("📋",
                    "Your menu is empty",
                    "Start by adding a category such as \"Mains\" or \"Drinks\", then add "
                            + "items to it.",
                    "Add a category", this::onAddCategory));
        }
    }

    private VBox sectionBlock(MenuSection section) {
        VBox block = new VBox(11);
        block.getStyleClass().add("card");

        HBox header = new HBox(9);
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label(section.category().getName());
        title.getStyleClass().add("h3");

        Button rename = new Button("Rename");
        rename.getStyleClass().addAll("button", "btn-ghost", "btn-small");
        rename.setOnAction(event -> onRenameCategory(section.category()));

        Button delete = new Button("Delete category");
        delete.getStyleClass().addAll("button", "btn-ghost", "btn-small");
        delete.setOnAction(event -> onDeleteCategory(section.category()));

        header.getChildren().addAll(title,
                UiFactory.badge(section.itemCount() + " items", "badge-neutral"),
                UiFactory.spacer(), rename, delete);

        block.getChildren().add(header);

        if (section.isEmpty()) {
            block.getChildren().add(UiFactory.muted(
                    "No items in this category yet. Use \"Add menu item\" to put one here."));
            return block;
        }

        block.getChildren().add(UiFactory.divider());
        section.items().forEach(item -> block.getChildren().add(itemRow(item)));
        return block;
    }

    private HBox itemRow(MenuItem item) {
        HBox row = new HBox(12);
        row.getStyleClass().add("card-flat");
        row.setAlignment(Pos.CENTER_LEFT);
        if (!item.isAvailable()) {
            row.setOpacity(0.62);
        }

        StackPane thumb = new StackPane(new Label(item.getGlyph()));
        thumb.getStyleClass().addAll("item-thumb", "item-thumb-small");

        VBox details = new VBox(3);
        HBox.setHgrow(details, javafx.scene.layout.Priority.ALWAYS);

        HBox nameRow = new HBox(6);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        Label name = new Label(item.getName());
        name.getStyleClass().add("menu-item-name");
        nameRow.getChildren().add(name);
        if (item.isVegetarian()) {
            nameRow.getChildren().add(UiFactory.badge("VEG", "badge-success"));
        }
        if (item.isSpicy()) {
            nameRow.getChildren().add(UiFactory.badge("SPICY", "badge-warn"));
        }
        if (!item.isAvailable()) {
            nameRow.getChildren().add(UiFactory.badge("UNAVAILABLE", "badge-danger"));
        }

        Label description = new Label(item.getDescription());
        description.getStyleClass().add("muted-text");
        description.setWrapText(true);

        details.getChildren().addAll(nameRow, description,
                UiFactory.faint(item.getTimesOrdered() + " ordered so far"));

        Label price = new Label(MoneyUtil.format(item.getPrice()));
        price.getStyleClass().add("menu-item-price");
        price.setMinWidth(110);
        price.setAlignment(Pos.CENTER_RIGHT);

        Button toggle = new Button(item.isAvailable() ? "Mark sold out" : "Mark available");
        toggle.getStyleClass().addAll("button",
                item.isAvailable() ? "btn-neutral" : "btn-success", "btn-small");
        toggle.setOnAction(event -> act(() ->
                menuService.toggleAvailability(restaurant.getId(), item.getId())));

        Button edit = new Button("Edit");
        edit.getStyleClass().addAll("button", "btn-secondary", "btn-small");
        edit.setOnAction(event -> onEditItem(item));

        Button remove = new Button("✕");
        remove.getStyleClass().addAll("button", "btn-ghost", "btn-small");
        remove.setOnAction(event -> onRemoveItem(item));

        row.getChildren().addAll(thumb, details, price, toggle, edit, remove);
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
        render();
    }

    private void onAddCategory() {
        AlertUtil.prompt("New menu category",
                        "What should this section of the menu be called?", "")
                .ifPresent(name -> act(() ->
                        menuService.addCategory(restaurant.getId(), name, "")));
    }

    private void onRenameCategory(MenuCategory category) {
        AlertUtil.prompt("Rename category", "New name for \"" + category.getName() + "\"",
                        category.getName())
                .ifPresent(name -> act(() -> menuService.renameCategory(
                        restaurant.getId(), category.getId(), name, category.getDescription())));
    }

    private void onDeleteCategory(MenuCategory category) {
        int itemCount = menuService.itemsOf(restaurant.getId()).stream()
                .filter(item -> item.getCategoryId() == category.getId())
                .toList().size();

        boolean confirmed = AlertUtil.confirm("Delete this category?",
                itemCount == 0
                        ? "\"" + category.getName() + "\" will be removed from your menu."
                        : "\"" + category.getName() + "\" and the " + itemCount
                        + " items inside it will be removed from your menu. Orders already "
                        + "placed keep their own copies and are unaffected.",
                "Delete category");

        if (confirmed) {
            act(() -> menuService.removeCategory(restaurant.getId(), category.getId()));
        }
    }

    private void onRemoveItem(MenuItem item) {
        boolean confirmed = AlertUtil.confirm("Remove this item?",
                "\"" + item.getName() + "\" will be taken off your menu. Orders that already "
                        + "contain it keep their own copy and are unaffected.",
                "Remove item");
        if (confirmed) {
            act(() -> menuService.removeItem(restaurant.getId(), item.getId()));
        }
    }

    private void onAddItem() {
        if (menuService.categoriesOf(restaurant.getId()).isEmpty()) {
            AlertUtil.warn("Add a category first",
                    "Every menu item belongs to a category. Create one, then add items to it.");
            return;
        }
        openItemDialog(null);
    }

    private void onEditItem(MenuItem item) {
        openItemDialog(item);
    }

    /** Opens the shared add/edit dialog and refreshes if it saved something. */
    private void openItemDialog(MenuItem existing) {
        MenuItemDialogController controller = navigator.openDialog(
                FxmlView.RESTAURANT_MENU_ITEM_DIALOG,
                existing == null ? "Add menu item" : "Edit menu item",
                (MenuItemDialogController dialog) ->
                        dialog.prepare(restaurant.getId(), existing));

        if (controller != null && controller.isSaved()) {
            render();
        }
    }

}
