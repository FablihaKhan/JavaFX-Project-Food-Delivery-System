package com.foodexpress.controller.customer;

import com.foodexpress.exception.AppException;
import com.foodexpress.exception.ValidationException;
import com.foodexpress.model.Order;
import com.foodexpress.model.enums.ReviewTarget;
import com.foodexpress.service.ReviewService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * The star-rating dialog, used for both restaurant and rider reviews.
 *
 * <p>The eligibility rules — delivered order, own order, one review per target — belong to
 * {@link ReviewService}. This screen collects the rating and shows whatever it objects to.</p>
 */
public class ReviewDialogController implements Navigator.DialogAware {

    private static final String[] RATING_WORDS = {
            "", "Poor", "Not great", "Fine", "Good", "Excellent"
    };

    private final ReviewService reviewService;
    private final SessionManager session;

    @FXML private Label titleLabel;
    @FXML private Label subtitleLabel;
    @FXML private VBox errorBox;
    @FXML private Label errorLabel;
    @FXML private HBox starsBox;
    @FXML private Label ratingLabel;
    @FXML private TextArea commentArea;
    @FXML private Button submitButton;
    @FXML private Button cancelButton;

    private Stage dialogStage;
    private Order order;
    private ReviewTarget target;
    private int rating;
    private boolean submitted;

    public ReviewDialogController(ReviewService reviewService, SessionManager session) {
        this.reviewService = reviewService;
        this.session = session;
    }

    @Override
    public void setDialogStage(Stage stage) {
        this.dialogStage = stage;
    }

    @FXML
    private void initialize() {
        hideError();
        buildStars();

        submitButton.setOnAction(event -> onSubmit());
        cancelButton.setOnAction(event -> close());
    }

    /** Configures the dialog before it is shown. */
    public void prepare(Order order, ReviewTarget target) {
        this.order = order;
        this.target = target;

        titleLabel.setText(target == ReviewTarget.RESTAURANT
                ? "Review " + order.getRestaurantName()
                : "Review " + order.getRiderName());
        subtitleLabel.setText("Order " + order.getOrderNumber()
                + (target == ReviewTarget.RESTAURANT
                ? " · how was the food?" : " · how was the delivery?"));
    }

    private void buildStars() {
        starsBox.getChildren().clear();
        for (int star = 1; star <= 5; star++) {
            final int value = star;
            Button button = new Button("★");
            button.getStyleClass().add("star-button");
            if (star <= rating) {
                button.getStyleClass().add("filled");
            }
            button.setOnAction(event -> {
                rating = value;
                ratingLabel.setText(RATING_WORDS[value]);
                buildStars();
                hideError();
            });
            starsBox.getChildren().add(button);
        }
    }

    private void onSubmit() {
        hideError();
        try {
            if (rating == 0) {
                throw new ValidationException("Choose a rating between 1 and 5 stars.");
            }

            long customerId = session.requireCustomer().getId();
            if (target == ReviewTarget.RESTAURANT) {
                reviewService.reviewRestaurant(order.getId(), customerId, rating,
                        commentArea.getText());
            } else {
                reviewService.reviewRider(order.getId(), customerId, rating,
                        commentArea.getText());
            }

            submitted = true;
            close();
        } catch (AppException e) {
            showError(e.getMessage());
        }
    }

    /** Whether the dialog closed by submitting rather than by cancelling. */
    public boolean isSubmitted() {
        return submitted;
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
