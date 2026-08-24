package com.foodexpress.controller.restaurant;

import java.util.List;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.Review;
import com.foodexpress.service.RestaurantService;
import com.foodexpress.service.ReviewService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.DateTimeUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * What customers said about this restaurant.
 *
 * <p>Read-only: a manager can see reviews but cannot alter or remove them.</p>
 */
public class RestaurantReviewsController {

    private final RestaurantService restaurantService;
    private final ReviewService reviewService;
    private final SessionManager session;

    @FXML private Label averageLabel;
    @FXML private Label starsLabel;
    @FXML private Label countLabel;
    @FXML private VBox distributionBox;
    @FXML private VBox reviewsBox;
    @FXML private ScrollPane listScroll;
    @FXML private StackPane statePane;

    public RestaurantReviewsController(RestaurantService restaurantService,
                                       ReviewService reviewService, SessionManager session) {
        this.restaurantService = restaurantService;
        this.reviewService = reviewService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        Restaurant restaurant =
                restaurantService.requireForManager(session.requireManager().getId());
        List<Review> reviews = reviewService.reviewsOfRestaurant(restaurant.getId());

        renderHeader(reviews);
        renderDistribution(reviews);
        renderList(reviews);
    }

    private void renderHeader(List<Review> reviews) {
        if (reviews.isEmpty()) {
            averageLabel.setText("-");
            starsLabel.setText("☆☆☆☆☆");
            countLabel.setText("No reviews yet");
            return;
        }

        double average = reviews.stream().mapToInt(Review::getRating).average().orElse(0);
        int rounded = (int) Math.round(average);

        averageLabel.setText(String.format("%.1f", average));
        starsLabel.setText("★".repeat(rounded) + "☆".repeat(5 - rounded));
        countLabel.setText(reviews.size() == 1 ? "1 review" : reviews.size() + " reviews");
    }

    /** A five-row bar chart of how the ratings are spread. */
    private void renderDistribution(List<Review> reviews) {
        distributionBox.getChildren().clear();
        if (reviews.isEmpty()) {
            return;
        }

        for (int stars = 5; stars >= 1; stars--) {
            final int value = stars;
            long count = reviews.stream().filter(review -> review.getRating() == value).count();

            HBox row = new HBox(9);
            row.setAlignment(Pos.CENTER_LEFT);

            Label label = new Label(stars + " ★");
            label.getStyleClass().add("faint-text");
            label.setMinWidth(30);

            StackPane track = new StackPane();
            track.getStyleClass().add("bar-track");
            track.setAlignment(Pos.CENTER_LEFT);
            track.setPrefWidth(200);
            track.setMinWidth(200);

            StackPane fill = new StackPane();
            fill.getStyleClass().add("bar-fill");
            fill.setMaxWidth(reviews.isEmpty() ? 0 : ((double) count / reviews.size()) * 200);
            track.getChildren().add(fill);

            Label countLabelForRow = new Label(String.valueOf(count));
            countLabelForRow.getStyleClass().add("faint-text");
            countLabelForRow.setMinWidth(24);

            row.getChildren().addAll(label, track, countLabelForRow);
            distributionBox.getChildren().add(row);
        }
    }

    private void renderList(List<Review> reviews) {
        reviewsBox.getChildren().clear();

        boolean empty = reviews.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        listScroll.setVisible(!empty);
        listScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyState("⭐", "No reviews yet",
                    "Customers can review an order once it has been delivered. Their reviews "
                            + "will appear here."));
            return;
        }

        for (Review review : reviews) {
            VBox card = new VBox(7);
            card.getStyleClass().add("review-card");

            HBox header = new HBox(9);
            header.setAlignment(Pos.CENTER_LEFT);

            Label stars = new Label(review.getStars());
            stars.setStyle("-fx-text-fill: #F5A623; -fx-font-size: 15px;");

            Label who = new Label(review.getCustomerName());
            who.getStyleClass().add("h4");

            header.getChildren().addAll(stars, who,
                    UiFactory.badge(review.getOrderNumber(), "badge-neutral"),
                    UiFactory.spacer(),
                    UiFactory.faint(DateTimeUtil.relative(review.getCreatedAt())));

            card.getChildren().add(header);

            if (review.hasComment()) {
                Label comment = new Label(review.getComment());
                comment.getStyleClass().add("body-text");
                comment.setWrapText(true);
                card.getChildren().add(comment);
            } else {
                card.getChildren().add(UiFactory.faint("No written comment."));
            }

            reviewsBox.getChildren().add(card);
        }
    }
}
