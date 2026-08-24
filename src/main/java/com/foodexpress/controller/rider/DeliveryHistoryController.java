package com.foodexpress.controller.rider;

import java.math.BigDecimal;
import java.util.List;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.model.DeliveryAssignment;
import com.foodexpress.service.RiderService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Everything this rider has delivered, newest first.
 *
 * <p>Scoped to the signed-in rider, so one rider can never see another's work.</p>
 */
public class DeliveryHistoryController {

    private final RiderService riderService;
    private final SessionManager session;

    @FXML private Label summaryLabel;
    @FXML private Label earnedLabel;
    @FXML private VBox historyBox;
    @FXML private ScrollPane listScroll;
    @FXML private StackPane statePane;

    public DeliveryHistoryController(RiderService riderService, SessionManager session) {
        this.riderService = riderService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        List<DeliveryAssignment> completed =
                riderService.completedAssignmentsOf(session.requireRider().getId());

        BigDecimal earned = MoneyUtil.ZERO;
        for (DeliveryAssignment assignment : completed) {
            earned = MoneyUtil.add(earned, assignment.getEarning());
        }

        summaryLabel.setText(completed.size() == 1
                ? "1 completed delivery this session"
                : completed.size() + " completed deliveries this session");
        earnedLabel.setText("Earned " + MoneyUtil.format(earned));

        historyBox.getChildren().clear();
        completed.forEach(assignment -> historyBox.getChildren().add(row(assignment)));

        boolean empty = completed.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        listScroll.setVisible(!empty);
        listScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyState("📦", "No deliveries yet",
                    "Deliveries you complete during this session appear here, with what each "
                            + "one earned and how long it took."));
        }
    }

    private HBox row(DeliveryAssignment assignment) {
        HBox card = new HBox(12);
        card.getStyleClass().add("card-flat");
        card.setAlignment(Pos.CENTER_LEFT);

        VBox details = new VBox(3);
        Label header = new Label(assignment.getOrderNumber() + "  ·  "
                + assignment.getRestaurantName());
        header.getStyleClass().add("h4");

        Label address = new Label(assignment.getDeliveryAddress());
        address.getStyleClass().add("muted-text");
        address.setWrapText(true);

        long minutes = assignment.getDeliveryMinutes();
        Label timing = new Label("Delivered "
                + DateTimeUtil.relative(assignment.getDeliveredAt())
                + (minutes < 0 ? "" : "  ·  took " + DateTimeUtil.minutesLabel((int) minutes)));
        timing.getStyleClass().add("faint-text");

        details.getChildren().addAll(header, address, timing);

        Label earning = new Label(MoneyUtil.format(assignment.getEarning()));
        earning.getStyleClass().add("money-text");

        card.getChildren().addAll(details, UiFactory.spacer(), earning);
        return card;
    }
}
