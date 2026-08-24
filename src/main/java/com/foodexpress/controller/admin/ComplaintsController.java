package com.foodexpress.controller.admin;

import java.util.List;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Complaint;
import com.foodexpress.model.enums.ComplaintStatus;
import com.foodexpress.service.AdminService;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.DateTimeUtil;

import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * What customers have reported, and what the admin did about it.
 *
 * <p>Resolving or dismissing a complaint notifies the customer who raised it.</p>
 */
public class ComplaintsController {

    /** The tabs across the top of the list. */
    private enum Filter {
        OPEN("Open"),
        ALL("All"),
        RESOLVED("Resolved");

        private final String label;

        Filter(String label) {
            this.label = label;
        }
    }

    private final AdminService adminService;

    @FXML private HBox filterChips;
    @FXML private Label countLabel;
    @FXML private VBox complaintsBox;
    @FXML private ScrollPane listScroll;
    @FXML private StackPane statePane;

    private Filter filter = Filter.OPEN;

    public ComplaintsController(AdminService adminService) {
        this.adminService = adminService;
    }

    @FXML
    private void initialize() {
        renderChips();
        render();
    }

    private void renderChips() {
        filterChips.getChildren().clear();
        for (Filter option : Filter.values()) {
            Label chip = new Label(option.label);
            chip.getStyleClass().add("chip");
            if (option == filter) {
                chip.getStyleClass().add("selected");
            }
            chip.setOnMouseClicked(event -> {
                filter = option;
                renderChips();
                render();
            });
            filterChips.getChildren().add(chip);
        }
    }

    private void render() {
        List<Complaint> shown = switch (filter) {
            case OPEN -> adminService.openComplaints();
            case ALL -> adminService.allComplaints();
            case RESOLVED -> adminService.allComplaints().stream()
                    .filter(complaint -> !complaint.isOpen())
                    .toList();
        };

        complaintsBox.getChildren().clear();
        shown.forEach(complaint -> complaintsBox.getChildren().add(complaintCard(complaint)));

        countLabel.setText(shown.size() == 1 ? "1 complaint" : shown.size() + " complaints");

        boolean empty = shown.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        listScroll.setVisible(!empty);
        listScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyState("✅",
                    filter == Filter.OPEN ? "No open complaints" : "No complaints here",
                    filter == Filter.OPEN
                            ? "Everything reported by customers has been dealt with."
                            : "No complaint matches this filter."));
        }
    }

    private VBox complaintCard(Complaint complaint) {
        VBox card = new VBox(10);
        card.getStyleClass().add("card");

        HBox header = new HBox(9);
        header.setAlignment(Pos.CENTER_LEFT);

        Label subject = new Label(complaint.getSubject());
        subject.getStyleClass().add("h3");

        header.getChildren().addAll(subject,
                UiFactory.badge(complaint.getStatus().getLabel().toUpperCase(),
                        complaint.getStatus().badgeStyleClass()),
                UiFactory.spacer(),
                UiFactory.faint(DateTimeUtil.relative(complaint.getCreatedAt())));

        Label who = new Label(complaint.getRaisedByName() + "  ·  order "
                + complaint.getOrderNumber());
        who.getStyleClass().add("muted-text");

        Label details = new Label(complaint.getDetails());
        details.getStyleClass().add("body-text");
        details.setWrapText(true);

        card.getChildren().addAll(header, who, details);

        if (!complaint.getResolutionNote().isBlank()) {
            VBox resolution = new VBox(3);
            resolution.getStyleClass().add("card-flat");
            Label label = new Label("What we did");
            label.getStyleClass().add("field-label");
            Label note = new Label(complaint.getResolutionNote());
            note.getStyleClass().add("muted-text");
            note.setWrapText(true);
            resolution.getChildren().addAll(label, note);
            card.getChildren().add(resolution);
        }

        if (complaint.isOpen()) {
            HBox actions = new HBox(9);
            actions.setAlignment(Pos.CENTER_LEFT);
            actions.getChildren().add(UiFactory.spacer());

            if (complaint.getStatus() == ComplaintStatus.OPEN) {
                actions.getChildren().add(button("Start reviewing", "btn-secondary",
                        () -> act(() -> adminService.updateComplaint(complaint.getId(),
                                ComplaintStatus.IN_REVIEW, complaint.getResolutionNote()))));
            }
            actions.getChildren().add(button("Dismiss", "btn-neutral",
                    () -> onClose(complaint, ComplaintStatus.DISMISSED)));
            actions.getChildren().add(button("Resolve", "btn-success",
                    () -> onClose(complaint, ComplaintStatus.RESOLVED)));

            card.getChildren().addAll(UiFactory.divider(), actions);
        }

        return card;
    }

    private Button button(String text, String styleClass, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().addAll("button", styleClass, "btn-small");
        button.setOnAction(event -> action.run());
        return button;
    }

    private void onClose(Complaint complaint, ComplaintStatus status) {
        AlertUtil.prompt(
                        status == ComplaintStatus.RESOLVED ? "Resolve this complaint"
                                : "Dismiss this complaint",
                        "What should the customer be told?",
                        complaint.getResolutionNote())
                .ifPresent(note -> act(() ->
                        adminService.updateComplaint(complaint.getId(), status, note)));
    }

    private void act(Runnable operation) {
        try {
            operation.run();
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        render();
    }
}
