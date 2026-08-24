package com.foodexpress.controller.admin;

import java.util.ArrayList;
import java.util.List;

import com.foodexpress.controller.common.TableFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Rider;
import com.foodexpress.model.enums.RiderApprovalStatus;
import com.foodexpress.service.AdminService;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;

/**
 * The admin's rider list, with approval and suspension.
 *
 * <p>Only an approved, online rider can be given a delivery, so suspending one takes them
 * offline immediately.</p>
 */
public class RiderManagementController {

    /** The tabs across the top of the list. */
    private enum Filter {
        ALL("All"),
        PENDING("Awaiting approval"),
        APPROVED("Approved"),
        ONLINE("Online now"),
        SUSPENDED("Suspended");

        private final String label;

        Filter(String label) {
            this.label = label;
        }
    }

    private final AdminService adminService;

    @FXML private HBox filterChips;
    @FXML private Label countLabel;
    @FXML private TableView<Rider> table;
    @FXML private TableColumn<Rider, String> nameColumn;
    @FXML private TableColumn<Rider, String> vehicleColumn;
    @FXML private TableColumn<Rider, String> zoneColumn;
    @FXML private TableColumn<Rider, String> deliveriesColumn;
    @FXML private TableColumn<Rider, String> earningsColumn;
    @FXML private TableColumn<Rider, String> ratingColumn;
    @FXML private TableColumn<Rider, String> stateColumn;
    @FXML private TableColumn<Rider, Void> actionColumn;

    private final ObservableList<Rider> rows = FXCollections.observableArrayList();
    private Filter filter = Filter.ALL;

    public RiderManagementController(AdminService adminService) {
        this.adminService = adminService;
    }

    @FXML
    private void initialize() {
        TableFactory.text(nameColumn, Rider::getFullName);
        TableFactory.text(vehicleColumn, Rider::getVehicleLabel);
        TableFactory.text(zoneColumn, Rider::getZone);
        TableFactory.numeric(deliveriesColumn,
                rider -> String.valueOf(rider.getCompletedDeliveries()));
        TableFactory.numeric(earningsColumn,
                rider -> MoneyUtil.format(rider.getTotalEarnings()));
        TableFactory.numeric(ratingColumn, rider -> rider.getRatingCount() == 0 ? "-"
                : String.format("%.1f", rider.getRating()));
        TableFactory.badge(stateColumn, this::stateLabel, this::stateStyle);
        TableFactory.actions(actionColumn, this::actionsFor);

        table.setItems(rows);
        table.setPlaceholder(TableFactory.emptyPlaceholder("No riders here",
                "No rider matches this filter."));

        renderChips();
        render();
    }

    /** Approval state, or "ONLINE" when an approved rider is actually available. */
    private String stateLabel(Rider rider) {
        if (rider.getApprovalStatus() == RiderApprovalStatus.APPROVED) {
            return rider.isOnline() ? "ONLINE" : "OFFLINE";
        }
        return rider.getApprovalStatus().getLabel().toUpperCase();
    }

    private String stateStyle(Rider rider) {
        return switch (rider.getApprovalStatus()) {
            case APPROVED -> rider.isOnline() ? "badge-success" : "badge-neutral";
            case PENDING -> "badge-warn";
            case SUSPENDED -> "badge-danger";
        };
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
        List<Rider> filtered = adminService.allRiders().stream()
                .filter(rider -> switch (filter) {
                    case ALL -> true;
                    case PENDING -> rider.getApprovalStatus() == RiderApprovalStatus.PENDING;
                    case APPROVED -> rider.getApprovalStatus() == RiderApprovalStatus.APPROVED;
                    case ONLINE -> rider.isAvailableForAssignment();
                    case SUSPENDED -> rider.getApprovalStatus() == RiderApprovalStatus.SUSPENDED;
                })
                .toList();

        rows.setAll(filtered);
        countLabel.setText(filtered.size() == 1 ? "1 rider" : filtered.size() + " riders");
        table.refresh();
    }

    private List<Button> actionsFor(Rider rider) {
        List<Button> buttons = new ArrayList<>();

        if (rider.getApprovalStatus() != RiderApprovalStatus.APPROVED) {
            buttons.add(TableFactory.button("Approve", "btn-success", () -> act(() ->
                    adminService.setRiderApproval(rider.getId(),
                            RiderApprovalStatus.APPROVED))));
        }
        if (rider.getApprovalStatus() != RiderApprovalStatus.SUSPENDED) {
            buttons.add(TableFactory.button("Suspend", "btn-danger", () -> onSuspend(rider)));
        }
        return buttons;
    }

    private void onSuspend(Rider rider) {
        boolean confirmed = AlertUtil.confirm("Suspend this rider?",
                rider.getFullName() + " will be taken offline immediately and cannot accept "
                        + "further deliveries. Any delivery already in progress is unaffected.",
                "Suspend rider");
        if (confirmed) {
            act(() -> adminService.setRiderApproval(rider.getId(),
                    RiderApprovalStatus.SUSPENDED));
        }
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
