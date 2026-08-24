package com.foodexpress.controller.restaurant;

import java.util.List;

import com.foodexpress.controller.common.ContentRouter;
import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.dto.SalesSummary;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Review;
import com.foodexpress.service.AnalyticsService;
import com.foodexpress.service.OrderService;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.service.ReviewService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The manager's landing screen: their restaurant at a glance.
 *
 * <p>Everything shown belongs to the manager's own restaurant, resolved from the session by
 * {@link RestaurantService#requireForManager(long)}. A manager never sees, and cannot reach,
 * another restaurant's figures.</p>
 */
public class RestaurantDashboardController {

    private final RestaurantService restaurantService;
    private final OrderService orderService;
    private final AnalyticsService analyticsService;
    private final ReviewService reviewService;
    private final SessionManager session;
    private final ContentRouter router;

    @FXML private StackPane banner;
    @FXML private Label bannerGlyph;
    @FXML private Label nameLabel;
    @FXML private Label statusBadge;
    @FXML private Label approvalBadge;
    @FXML private Label descriptionLabel;
    @FXML private Label locationLabel;
    @FXML private Button toggleOpenButton;
    @FXML private Label toggleHint;
    @FXML private FlowPane statsPane;
    @FXML private Label attentionCount;
    @FXML private VBox attentionBox;
    @FXML private Button allOrdersButton;
    @FXML private VBox topItemsBox;
    @FXML private VBox reviewsBox;

    private Restaurant restaurant;

    public RestaurantDashboardController(RestaurantService restaurantService,
                                         OrderService orderService,
                                         AnalyticsService analyticsService,
                                         ReviewService reviewService, SessionManager session,
                                         ContentRouter router) {
        this.restaurantService = restaurantService;
        this.orderService = orderService;
        this.analyticsService = analyticsService;
        this.reviewService = reviewService;
        this.session = session;
        this.router = router;
    }

    @FXML
    private void initialize() {
        restaurant = restaurantService.requireForManager(session.requireManager().getId());

        toggleOpenButton.setOnAction(event -> onToggleOpen());
        allOrdersButton.setOnAction(event -> router.showRoot(FxmlView.RESTAURANT_ORDERS,
                "Incoming orders", "Accept, prepare and hand over"));

        render();
    }

    private void render() {
        renderHeader();
        renderStats();
        renderAttention();
        renderTopItems();
        renderReviews();
    }

    private void renderHeader() {
        banner.setStyle("-fx-background-color: linear-gradient(to bottom right, "
                + restaurant.getBannerColor() + ", " + restaurant.getBannerColor()
                + "); -fx-background-radius: 14;");
        bannerGlyph.setText(restaurant.getGlyph());

        nameLabel.setText(restaurant.getName());
        descriptionLabel.setText(restaurant.getDescription());
        locationLabel.setText(restaurant.getCuisineCategory() + "  ·  "
                + restaurant.getLocationLabel() + "  ·  "
                + DateTimeUtil.minutesLabel(restaurant.getEstimatedMinutes()) + " typical");

        statusBadge.setText(restaurant.isOpen() ? "OPEN" : "CLOSED");
        statusBadge.getStyleClass().setAll("badge",
                restaurant.isOpen() ? "badge-open" : "badge-closed");

        approvalBadge.setText(restaurant.getApprovalStatus().getLabel().toUpperCase());
        approvalBadge.getStyleClass().setAll("badge", switch (restaurant.getApprovalStatus()) {
            case APPROVED -> "badge-success";
            case PENDING -> "badge-warn";
            case REJECTED -> "badge-danger";
        });

        toggleOpenButton.setText(restaurant.isOpen() ? "Close restaurant" : "Open restaurant");
        toggleOpenButton.getStyleClass().setAll("button",
                restaurant.isOpen() ? "btn-neutral" : "btn-primary");
        toggleHint.setText(restaurant.isOpen()
                ? "Customers can order right now"
                : "Customers cannot add your food to a cart");
    }

    private void renderStats() {
        SalesSummary sales = analyticsService.salesFor(restaurant.getId());
        List<Order> incoming = orderService.incomingOrders(restaurant.getId());

        statsPane.getChildren().setAll(
                UiFactory.statTile("Orders in progress", String.valueOf(incoming.size()),
                        "Active right now", "stat-tile-accent-brand"),
                UiFactory.statTile("Delivered", String.valueOf(sales.completedOrders()),
                        "Completed orders", "stat-tile-accent-green"),
                UiFactory.statTile("Gross revenue", MoneyUtil.format(sales.grossRevenue()),
                        "From delivered orders", "stat-tile-accent-blue"),
                UiFactory.statTile("Average order", MoneyUtil.format(sales.averageOrderValue()),
                        "Per delivered order", "stat-tile-accent-amber"),
                UiFactory.statTile("Rating",
                        sales.reviewCount() == 0 ? "-"
                                : String.format("%.1f", sales.averageRating()),
                        sales.reviewCount() + " reviews", null));
    }

    /** The orders a manager still has to do something about. */
    private void renderAttention() {
        List<Order> needsAction = orderService.incomingOrders(restaurant.getId()).stream()
                .filter(order -> order.getStatus().isCancellableByCustomer()
                        || order.getStatus() == com.foodexpress.model.enums.OrderStatus.PREPARING)
                .toList();

        attentionCount.setText(String.valueOf(needsAction.size()));
        attentionBox.getChildren().clear();

        if (needsAction.isEmpty()) {
            attentionBox.getChildren().add(UiFactory.emptyState("✅", "Nothing waiting",
                    "Every order has been dealt with. New orders will appear here."));
            return;
        }

        needsAction.stream().limit(5).forEach(order -> {
            HBox row = new HBox(10);
            row.getStyleClass().add("card-flat");
            row.setAlignment(Pos.CENTER_LEFT);

            VBox details = new VBox(2);
            Label header = new Label(order.getOrderNumber() + "  ·  " + order.getCustomerName());
            header.getStyleClass().add("h4");
            Label items = new Label(order.getItemsSummary());
            items.getStyleClass().add("muted-text");
            items.setWrapText(true);
            details.getChildren().addAll(header, items);

            Label total = new Label(MoneyUtil.format(order.getGrandTotal()));
            total.getStyleClass().add("money-text");

            row.getChildren().addAll(UiFactory.statusBadge(order.getStatus()), details,
                    UiFactory.spacer(), total);
            attentionBox.getChildren().add(row);
        });
    }

    private void renderTopItems() {
        SalesSummary sales = analyticsService.salesFor(restaurant.getId());
        topItemsBox.getChildren().clear();

        if (sales.topItems().isEmpty()) {
            topItemsBox.getChildren().add(UiFactory.emptyState("📈", "No sales yet",
                    "Best sellers appear once orders have been delivered."));
            return;
        }

        int best = sales.topItems().get(0).quantity();
        sales.topItems().stream().limit(5).forEach(item -> {
            VBox row = new VBox(5);

            HBox header = new HBox(9);
            header.setAlignment(Pos.CENTER_LEFT);
            Label name = new Label(item.name());
            name.getStyleClass().add("body-text");
            Label figure = new Label(item.quantity() + " sold  ·  "
                    + MoneyUtil.format(item.revenue()));
            figure.getStyleClass().add("faint-text");
            header.getChildren().addAll(name, UiFactory.spacer(), figure);

            // A simple proportional bar, so the ranking reads at a glance.
            StackPane track = new StackPane();
            track.getStyleClass().add("bar-track");
            track.setAlignment(Pos.CENTER_LEFT);
            StackPane fill = new StackPane();
            fill.getStyleClass().add("bar-fill");
            fill.setMaxWidth(Math.max(0.06, (double) item.quantity() / best) * 340);
            track.getChildren().add(fill);

            row.getChildren().addAll(header, track);
            topItemsBox.getChildren().add(row);
        });
    }

    private void renderReviews() {
        List<Review> reviews = reviewService.reviewsOfRestaurant(restaurant.getId());
        reviewsBox.getChildren().clear();

        if (reviews.isEmpty()) {
            reviewsBox.getChildren().add(UiFactory.emptyState("⭐", "No reviews yet",
                    "Reviews appear once customers rate a delivered order."));
            return;
        }

        reviews.stream().limit(3).forEach(review -> {
            VBox card = new VBox(4);
            card.getStyleClass().add("card-flat");

            HBox header = new HBox(9);
            header.setAlignment(Pos.CENTER_LEFT);
            Label stars = new Label(review.getStars());
            stars.setStyle("-fx-text-fill: #F5A623;");
            Label who = new Label(review.getCustomerName());
            who.getStyleClass().add("h4");
            header.getChildren().addAll(stars, who, UiFactory.spacer(),
                    UiFactory.faint(DateTimeUtil.relative(review.getCreatedAt())));

            card.getChildren().add(header);
            if (review.hasComment()) {
                Label comment = new Label(review.getComment());
                comment.getStyleClass().add("muted-text");
                comment.setWrapText(true);
                card.getChildren().add(comment);
            }
            reviewsBox.getChildren().add(card);
        });
    }

    // =========================================================================
    // Actions
    // =========================================================================

    private void onToggleOpen() {
        boolean opening = !restaurant.isOpen();

        if (!opening) {
            boolean confirmed = AlertUtil.confirm("Close the restaurant?",
                    "While closed, customers cannot add your food to a cart or place an order. "
                            + "Orders already in progress are not affected.", "Close restaurant");
            if (!confirmed) {
                return;
            }
        }

        restaurantService.setOpen(session.requireManager(), restaurant.getId(), opening);
        render();
    }
}
