package com.foodexpress.controller.admin;

import java.util.ArrayList;
import java.util.List;

import com.foodexpress.controller.common.TableFactory;
import com.foodexpress.model.Order;
import com.foodexpress.model.Restaurant;
import com.foodexpress.model.enums.OrderStatus;
import com.foodexpress.service.AdminService;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

/**
 * Every order on the platform, filterable by status and restaurant.
 *
 * <p>Read-only. Anything an admin can change about an order is done from the rider-assignment
 * screen, so this one stays a clean overview.</p>
 */
public class OrderMonitoringController {

    /** The "no filter" entry in the status dropdown. */
    private static final OrderStatus ANY_STATUS = null;

    private final AdminService adminService;

    @FXML private TextField searchField;
    @FXML private ComboBox<OrderStatus> statusCombo;
    @FXML private ComboBox<Restaurant> restaurantCombo;
    @FXML private Label countLabel;
    @FXML private TableView<Order> table;
    @FXML private TableColumn<Order, String> numberColumn;
    @FXML private TableColumn<Order, String> customerColumn;
    @FXML private TableColumn<Order, String> restaurantColumn;
    @FXML private TableColumn<Order, String> itemsColumn;
    @FXML private TableColumn<Order, String> totalColumn;
    @FXML private TableColumn<Order, String> statusColumn;
    @FXML private TableColumn<Order, String> riderColumn;
    @FXML private TableColumn<Order, String> placedColumn;

    private final ObservableList<Order> rows = FXCollections.observableArrayList();

    public OrderMonitoringController(AdminService adminService) {
        this.adminService = adminService;
    }

    @FXML
    private void initialize() {
        TableFactory.text(numberColumn, Order::getOrderNumber);
        TableFactory.text(customerColumn, Order::getCustomerName);
        TableFactory.text(restaurantColumn, Order::getRestaurantName);
        TableFactory.text(itemsColumn, Order::getItemsSummary);
        TableFactory.numeric(totalColumn, order -> MoneyUtil.format(order.getGrandTotal()));
        TableFactory.badge(statusColumn,
                order -> order.getStatus().getLabel().toUpperCase(),
                order -> order.getStatus().badgeStyleClass());
        TableFactory.text(riderColumn,
                order -> order.hasRider() ? order.getRiderName() : "-");
        TableFactory.text(placedColumn, order -> DateTimeUtil.relative(order.getPlacedAt()));

        table.setItems(rows);
        table.setPlaceholder(TableFactory.emptyPlaceholder("No orders match",
                "Try a different status, restaurant or search term."));

        setUpStatusFilter();
        setUpRestaurantFilter();

        searchField.textProperty().addListener((obs, old, value) -> render());
        render();
    }

    private void setUpStatusFilter() {
        List<OrderStatus> options = new ArrayList<>();
        options.add(ANY_STATUS);
        options.addAll(List.of(OrderStatus.values()));

        statusCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(OrderStatus status) {
                return status == null ? "Any status" : status.getLabel();
            }

            @Override
            public OrderStatus fromString(String text) {
                return null;
            }
        });
        statusCombo.getItems().setAll(options);
        statusCombo.getSelectionModel().selectFirst();
        statusCombo.valueProperty().addListener((obs, old, value) -> render());
    }

    private void setUpRestaurantFilter() {
        List<Restaurant> options = new ArrayList<>();
        options.add(null);
        options.addAll(adminService.allRestaurants());

        restaurantCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Restaurant restaurant) {
                return restaurant == null ? "Any restaurant" : restaurant.getName();
            }

            @Override
            public Restaurant fromString(String text) {
                return null;
            }
        });
        restaurantCombo.getItems().setAll(options);
        restaurantCombo.getSelectionModel().selectFirst();
        restaurantCombo.valueProperty().addListener((obs, old, value) -> render());
    }

    private void render() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim()
                .toLowerCase();
        OrderStatus status = statusCombo.getValue();
        Restaurant restaurant = restaurantCombo.getValue();

        List<Order> filtered = adminService.allOrders().stream()
                .filter(order -> status == null || order.getStatus() == status)
                .filter(order -> restaurant == null
                        || order.getRestaurantId() == restaurant.getId())
                .filter(order -> query.isEmpty()
                        || order.getOrderNumber().toLowerCase().contains(query)
                        || order.getCustomerName().toLowerCase().contains(query))
                .toList();

        rows.setAll(filtered);
        countLabel.setText(filtered.size() == 1 ? "1 order" : filtered.size() + " orders");
    }
}
