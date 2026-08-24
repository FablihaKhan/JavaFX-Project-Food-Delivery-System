package com.foodexpress.controller.admin;

import java.util.ArrayList;
import java.util.List;

import com.foodexpress.controller.common.TableFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.enums.RestaurantApprovalStatus;
import com.foodexpress.service.AdminService;
import com.foodexpress.service.AnalyticsService;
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
 * The admin's restaurant list, with approval and rejection.
 *
 * <p>Only an approved restaurant is visible to customers, so this screen is what puts a new
 * restaurant live or takes it off the platform.</p>
 */
public class RestaurantManagementController {

    /** The tabs across the top of the list. */
    private enum Filter {
        ALL("All"),
        PENDING("Awaiting approval"),
        APPROVED("Approved"),
        REJECTED("Rejected");

        private final String label;

        Filter(String label) {
            this.label = label;
        }
    }

    private final AdminService adminService;
    private final AnalyticsService analyticsService;

    @FXML private HBox filterChips;
    @FXML private Label countLabel;
    @FXML private TableView<Restaurant> table;
    @FXML private TableColumn<Restaurant, String> nameColumn;
    @FXML private TableColumn<Restaurant, String> categoryColumn;
    @FXML private TableColumn<Restaurant, String> areaColumn;
    @FXML private TableColumn<Restaurant, String> ordersColumn;
    @FXML private TableColumn<Restaurant, String> revenueColumn;
    @FXML private TableColumn<Restaurant, String> stateColumn;
    @FXML private TableColumn<Restaurant, String> approvalColumn;
    @FXML private TableColumn<Restaurant, Void> actionColumn;

    private final ObservableList<Restaurant> rows = FXCollections.observableArrayList();
    private Filter filter = Filter.ALL;

    public RestaurantManagementController(AdminService adminService,
                                          AnalyticsService analyticsService) {
        this.adminService = adminService;
        this.analyticsService = analyticsService;
    }

    @FXML
    private void initialize() {
        TableFactory.text(nameColumn, Restaurant::getName);
        TableFactory.text(categoryColumn, Restaurant::getCuisineCategory);
        TableFactory.text(areaColumn, Restaurant::getLocationLabel);
        TableFactory.numeric(ordersColumn, restaurant ->
                String.valueOf(analyticsService.salesFor(restaurant.getId()).totalOrders()));
        TableFactory.numeric(revenueColumn, restaurant ->
                MoneyUtil.format(analyticsService.salesFor(restaurant.getId()).grossRevenue()));
        TableFactory.badge(stateColumn,
                restaurant -> restaurant.isOpen() ? "OPEN" : "CLOSED",
                restaurant -> restaurant.isOpen() ? "badge-open" : "badge-closed");
        TableFactory.badge(approvalColumn,
                restaurant -> restaurant.getApprovalStatus().getLabel().toUpperCase(),
                restaurant -> switch (restaurant.getApprovalStatus()) {
                    case APPROVED -> "badge-success";
                    case PENDING -> "badge-warn";
                    case REJECTED -> "badge-danger";
                });
        TableFactory.actions(actionColumn, this::actionsFor);

        table.setItems(rows);
        table.setPlaceholder(TableFactory.emptyPlaceholder("No restaurants here",
                "No restaurant matches this filter."));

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
        List<Restaurant> filtered = adminService.allRestaurants().stream()
                .filter(restaurant -> switch (filter) {
                    case ALL -> true;
                    case PENDING -> restaurant.getApprovalStatus()
                            == RestaurantApprovalStatus.PENDING;
                    case APPROVED -> restaurant.getApprovalStatus()
                            == RestaurantApprovalStatus.APPROVED;
                    case REJECTED -> restaurant.getApprovalStatus()
                            == RestaurantApprovalStatus.REJECTED;
                })
                .toList();

        rows.setAll(filtered);
        countLabel.setText(filtered.size() == 1 ? "1 restaurant"
                : filtered.size() + " restaurants");
        table.refresh();
    }

    private List<Button> actionsFor(Restaurant restaurant) {
        List<Button> buttons = new ArrayList<>();

        if (restaurant.getApprovalStatus() != RestaurantApprovalStatus.APPROVED) {
            buttons.add(TableFactory.button("Approve", "btn-success",
                    () -> onApprove(restaurant)));
        }
        if (restaurant.getApprovalStatus() != RestaurantApprovalStatus.REJECTED) {
            buttons.add(TableFactory.button("Reject", "btn-danger",
                    () -> onReject(restaurant)));
        }
        return buttons;
    }

    private void onApprove(Restaurant restaurant) {
        act(() -> adminService.setRestaurantApproval(restaurant.getId(),
                RestaurantApprovalStatus.APPROVED));
    }

    private void onReject(Restaurant restaurant) {
        boolean confirmed = AlertUtil.confirm("Reject this restaurant?",
                restaurant.getName() + " will be hidden from customers and closed. Its manager "
                        + "will be told. You can approve it again later.",
                "Reject restaurant");
        if (confirmed) {
            act(() -> adminService.setRestaurantApproval(restaurant.getId(),
                    RestaurantApprovalStatus.REJECTED));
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
