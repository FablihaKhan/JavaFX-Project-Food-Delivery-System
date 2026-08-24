package com.foodexpress.controller.common;

import java.util.function.Consumer;

import com.foodexpress.model.MenuItem;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Builders for the repeated pieces of UI: restaurant cards, menu-item cards, badges, stat tiles
 * and the loading / empty / error placeholders.
 *
 * <p>Keeping them here means the same card looks identical wherever it appears, and a screen's
 * controller stays about behaviour rather than layout.</p>
 */
public final class UiFactory {

    private UiFactory() {
    }

    // =========================================================================
    // Badges and small parts
    // =========================================================================

    /** A coloured pill, e.g. an order status or an open/closed marker. */
    public static Label badge(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().addAll("badge", styleClass);
        return label;
    }

    public static Label statusBadge(OrderStatus status) {
        return badge(status.getLabel().toUpperCase(), status.badgeStyleClass());
    }

    public static Label openClosedBadge(boolean open) {
        return badge(open ? "OPEN" : "CLOSED", open ? "badge-open" : "badge-closed");
    }

    /** The green rating pill, or a neutral "New" marker when nobody has rated yet. */
    public static Label ratingPill(double rating, int ratingCount) {
        if (ratingCount == 0) {
            return badge("NEW", "badge-neutral");
        }
        Label label = new Label(String.format("★ %.1f", rating));
        label.getStyleClass().add("rating-pill");
        return label;
    }

    public static Label muted(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("muted-text");
        return label;
    }

    public static Label faint(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("faint-text");
        return label;
    }

    public static Label heading(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("h3");
        return label;
    }

    /** A horizontal spacer that pushes what follows to the right. */
    public static Region spacer() {
        Region region = new Region();
        HBox.setHgrow(region, Priority.ALWAYS);
        return region;
    }

    public static Region divider() {
        Region region = new Region();
        region.getStyleClass().add("divider");
        return region;
    }

    // =========================================================================
    // Restaurant card
    // =========================================================================

    /**
     * The card used on the customer's home and favourites screens.
     *
     * @param onOpen           run when the card is clicked
     * @param onToggleFavourite run when the heart is clicked; may be {@code null} to hide it
     * @param isFavourite      whether the heart starts filled
     */
    public static VBox restaurantCard(Restaurant restaurant, boolean isFavourite,
                                      Consumer<Restaurant> onOpen,
                                      Consumer<Restaurant> onToggleFavourite) {
        VBox card = new VBox();
        card.getStyleClass().add("restaurant-card");

        // --- banner ---------------------------------------------------------
        StackPane banner = new StackPane();
        banner.getStyleClass().add("restaurant-card-banner");
        banner.setStyle("-fx-background-color: linear-gradient(to bottom right, "
                + restaurant.getBannerColor() + ", " + shade(restaurant.getBannerColor()) + ");");

        Label glyph = new Label(restaurant.getGlyph());
        banner.getChildren().add(glyph);

        HBox bannerTop = new HBox(8);
        bannerTop.setPadding(new Insets(10));
        bannerTop.setAlignment(Pos.TOP_LEFT);
        bannerTop.getChildren().add(openClosedBadge(restaurant.isOpen()));
        bannerTop.getChildren().add(spacer());

        if (onToggleFavourite != null) {
            Button heart = new Button(isFavourite ? "♥" : "♡");
            heart.getStyleClass().addAll("button", "btn-ghost", "btn-small");
            heart.setStyle("-fx-text-fill: white; -fx-font-size: 16px;");
            heart.setOnAction(event -> {
                event.consume();
                onToggleFavourite.accept(restaurant);
            });
            bannerTop.getChildren().add(heart);
        }

        StackPane bannerStack = new StackPane(banner, bannerTop);
        StackPane.setAlignment(bannerTop, Pos.TOP_CENTER);

        // --- body -----------------------------------------------------------
        VBox body = new VBox();
        body.getStyleClass().add("restaurant-card-body");

        HBox titleRow = new HBox(8);
        titleRow.setAlignment(Pos.CENTER_LEFT);
        Label name = new Label(restaurant.getName());
        name.getStyleClass().add("restaurant-card-name");
        titleRow.getChildren().addAll(name, spacer(),
                ratingPill(restaurant.getRating(), restaurant.getRatingCount()));

        Label cuisine = new Label(restaurant.getCuisineCategory() + " · "
                + restaurant.getLocationLabel());
        cuisine.getStyleClass().add("restaurant-card-meta");

        // Two short lines rather than one long one, so nothing is clipped on a narrow card.
        Label timeAndFee = new Label(
                DateTimeUtil.minutesLabel(restaurant.getEstimatedMinutes())
                        + "   ·   " + MoneyUtil.format(restaurant.getDeliveryFee()) + " delivery");
        timeAndFee.getStyleClass().add("restaurant-card-meta");

        Label minimum = new Label(
                "Minimum order " + MoneyUtil.format(restaurant.getMinimumOrder()));
        minimum.getStyleClass().add("restaurant-card-meta");

        body.getChildren().addAll(titleRow, cuisine, timeAndFee, minimum);
        card.getChildren().addAll(bannerStack, body);

        if (onOpen != null) {
            card.setOnMouseClicked(event -> onOpen.accept(restaurant));
        }
        return card;
    }

    // =========================================================================
    // Menu item card
    // =========================================================================

    /**
     * The card used on a restaurant's menu.
     *
     * @param onAdd run when "Add" is pressed; the button is disabled for an unavailable item
     */
    public static HBox menuItemCard(MenuItem item, Consumer<MenuItem> onAdd) {
        HBox card = new HBox(13);
        card.getStyleClass().add("menu-item-card");
        card.setAlignment(Pos.CENTER_LEFT);
        if (!item.isAvailable()) {
            card.getStyleClass().add("unavailable");
        }

        StackPane thumb = new StackPane(new Label(item.getGlyph()));
        thumb.getStyleClass().add("item-thumb");
        thumb.setStyle("-fx-background-color: " + tint(item) + ";");

        VBox details = new VBox(4);
        HBox.setHgrow(details, Priority.ALWAYS);

        HBox nameRow = new HBox(6);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        Label name = new Label(item.getName());
        name.getStyleClass().add("menu-item-name");
        nameRow.getChildren().add(name);
        if (item.isPopular()) {
            nameRow.getChildren().add(badge("POPULAR", "badge-brand"));
        }
        if (item.isVegetarian()) {
            nameRow.getChildren().add(badge("VEG", "badge-success"));
        }
        if (item.isSpicy()) {
            nameRow.getChildren().add(badge("SPICY", "badge-warn"));
        }

        Label description = new Label(item.getDescription());
        description.getStyleClass().add("menu-item-desc");
        description.setWrapText(true);
        description.setMaxWidth(190);

        Label price = new Label(MoneyUtil.format(item.getPrice()));
        price.getStyleClass().add("menu-item-price");

        details.getChildren().addAll(nameRow, description, price);

        VBox action = new VBox(6);
        action.setAlignment(Pos.CENTER);

        Button add = new Button(item.isAvailable() ? "Add" : "Sold out");
        add.getStyleClass().addAll("button", item.isAvailable() ? "btn-primary" : "btn-neutral",
                "btn-small");
        add.setDisable(!item.isAvailable());
        if (onAdd != null) {
            add.setOnAction(event -> onAdd.accept(item));
        }
        action.getChildren().add(add);

        card.getChildren().addAll(thumb, details, action);
        return card;
    }

    // =========================================================================
    // Stat tile
    // =========================================================================

    /** A dashboard figure: big number, label above, hint below. */
    public static VBox statTile(String label, String value, String hint, String accentClass) {
        VBox tile = new VBox();
        tile.getStyleClass().add("stat-tile");
        if (accentClass != null) {
            tile.getStyleClass().add(accentClass);
        }

        Label labelNode = new Label(label.toUpperCase());
        labelNode.getStyleClass().add("stat-tile-label");
        Label valueNode = new Label(value);
        valueNode.getStyleClass().add("stat-tile-value");

        tile.getChildren().addAll(labelNode, valueNode);
        if (hint != null && !hint.isBlank()) {
            Label hintNode = new Label(hint);
            hintNode.getStyleClass().add("stat-tile-hint");
            tile.getChildren().add(hintNode);
        }
        return tile;
    }

    // =========================================================================
    // Loading, empty and error states
    // =========================================================================

    public static VBox loadingState(String message) {
        return statePane("⏳", "Loading", message, false);
    }

    public static VBox emptyState(String title, String message) {
        return statePane("🍽", title, message, false);
    }

    public static VBox emptyState(String glyph, String title, String message) {
        return statePane(glyph, title, message, false);
    }

    public static VBox errorState(String title, String message) {
        return statePane("⚠", title, message, true);
    }

    /** An empty state with an action button, e.g. "Clear filters". */
    public static VBox emptyStateWithAction(String glyph, String title, String message,
                                            String actionLabel, Runnable action) {
        VBox pane = statePane(glyph, title, message, false);
        Button button = new Button(actionLabel);
        button.getStyleClass().addAll("button", "btn-secondary", "btn-small");
        button.setOnAction(event -> action.run());
        pane.getChildren().add(button);
        return pane;
    }

    private static VBox statePane(String glyph, String title, String message, boolean error) {
        VBox pane = new VBox();
        pane.getStyleClass().add("state-pane");
        if (error) {
            pane.getStyleClass().add("error");
        }

        Label glyphNode = new Label(glyph);
        glyphNode.getStyleClass().add("state-glyph");
        Label titleNode = new Label(title);
        titleNode.getStyleClass().add("state-title");
        Label messageNode = new Label(message);
        messageNode.getStyleClass().add("state-message");
        messageNode.setWrapText(true);

        pane.getChildren().addAll(glyphNode, titleNode, messageNode);
        return pane;
    }

    // =========================================================================
    // Rows
    // =========================================================================

    /** A label-and-value row, used in summary panels. */
    public static HBox summaryRow(String label, String value, boolean highlight) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_LEFT);

        Label labelNode = new Label(label);
        labelNode.getStyleClass().add("summary-row-label");
        Label valueNode = new Label(value);
        valueNode.getStyleClass().add(highlight ? "summary-discount" : "summary-row-value");

        row.getChildren().addAll(labelNode, spacer(), valueNode);
        return row;
    }

    /** The bold grand-total row at the bottom of a summary panel. */
    public static HBox totalRow(String label, String value) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_LEFT);

        Label labelNode = new Label(label);
        labelNode.getStyleClass().add("summary-total-label");
        Label valueNode = new Label(value);
        valueNode.getStyleClass().add("summary-total-value");

        row.getChildren().addAll(labelNode, spacer(), valueNode);
        return row;
    }

    /** Puts a node in a container that fills the width available. */
    public static Node fillWidth(Region node) {
        node.setMaxWidth(Double.MAX_VALUE);
        return node;
    }

    // =========================================================================
    // Colour helpers
    // =========================================================================

    /** A darker version of a hex colour, for the card banner gradient. */
    private static String shade(String hexColor) {
        try {
            javafx.scene.paint.Color color = javafx.scene.paint.Color.web(hexColor);
            javafx.scene.paint.Color darker = color.deriveColor(0, 1.0, 0.72, 1.0);
            return String.format("#%02X%02X%02X",
                    (int) (darker.getRed() * 255),
                    (int) (darker.getGreen() * 255),
                    (int) (darker.getBlue() * 255));
        } catch (IllegalArgumentException e) {
            return "#B71C2B";
        }
    }

    /** Soft backgrounds for menu item thumbnails, so a long menu is not monotone. */
    private static final String[] THUMB_TINTS =
            {"#FFF1F3", "#FEF6E7", "#E9F7F1", "#EEF3FE", "#F4EFFB", "#FDF2F8"};

    /** Picks a stable tint for an item, so the same dish always looks the same. */
    private static String tint(MenuItem item) {
        return THUMB_TINTS[Math.abs(item.getName().hashCode()) % THUMB_TINTS.length];
    }
}
