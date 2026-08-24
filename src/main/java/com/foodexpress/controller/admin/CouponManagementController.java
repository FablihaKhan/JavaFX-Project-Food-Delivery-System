package com.foodexpress.controller.admin;

import java.util.ArrayList;
import java.util.List;

import com.foodexpress.controller.common.TableFactory;
import com.foodexpress.exception.AppException;
import com.foodexpress.model.Coupon;
import com.foodexpress.service.CouponService;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;
import com.foodexpress.util.Navigator;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

/**
 * Creating, editing and switching coupons on and off.
 *
 * <p>Deactivating a coupon stops it applying at checkout immediately, including for a customer
 * who already typed it into their cart: {@code CartService} re-validates on every recompute.</p>
 */
public class CouponManagementController {

    private final CouponService couponService;
    private final Navigator navigator;

    @FXML private Label countLabel;
    @FXML private Button addButton;
    @FXML private TableView<Coupon> table;
    @FXML private TableColumn<Coupon, String> codeColumn;
    @FXML private TableColumn<Coupon, String> typeColumn;
    @FXML private TableColumn<Coupon, String> benefitColumn;
    @FXML private TableColumn<Coupon, String> conditionColumn;
    @FXML private TableColumn<Coupon, String> usageColumn;
    @FXML private TableColumn<Coupon, String> stateColumn;
    @FXML private TableColumn<Coupon, Void> actionColumn;

    private final ObservableList<Coupon> rows = FXCollections.observableArrayList();

    public CouponManagementController(CouponService couponService, Navigator navigator) {
        this.couponService = couponService;
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        TableFactory.text(codeColumn, Coupon::getCode);
        TableFactory.text(typeColumn, coupon -> coupon.getType().getLabel());
        TableFactory.text(benefitColumn, Coupon::getBenefitLabel);
        TableFactory.text(conditionColumn, Coupon::getConditionLabel);
        TableFactory.numeric(usageColumn, coupon -> String.valueOf(coupon.getUsageCount()));
        TableFactory.badge(stateColumn, this::stateLabel, this::stateStyle);
        TableFactory.actions(actionColumn, this::actionsFor);

        table.setItems(rows);
        table.setPlaceholder(TableFactory.emptyPlaceholder("No coupons yet",
                "Create one to give customers a discount at checkout."));

        addButton.setOnAction(event -> openDialog(null));
        render();
    }

    private String stateLabel(Coupon coupon) {
        if (!coupon.isActive()) {
            return "INACTIVE";
        }
        return coupon.isExpired() ? "EXPIRED" : "ACTIVE";
    }

    private String stateStyle(Coupon coupon) {
        if (!coupon.isActive()) {
            return "badge-neutral";
        }
        return coupon.isExpired() ? "badge-danger" : "badge-success";
    }

    private void render() {
        List<Coupon> coupons = couponService.allCoupons();
        rows.setAll(coupons);
        countLabel.setText(coupons.size() == 1 ? "1 coupon" : coupons.size() + " coupons");
        table.refresh();
    }

    private List<Button> actionsFor(Coupon coupon) {
        List<Button> buttons = new ArrayList<>();
        buttons.add(TableFactory.button("Edit", "btn-secondary", () -> openDialog(coupon)));
        buttons.add(TableFactory.button(
                coupon.isActive() ? "Deactivate" : "Activate",
                coupon.isActive() ? "btn-neutral" : "btn-success",
                () -> onToggle(coupon)));
        return buttons;
    }

    private void onToggle(Coupon coupon) {
        if (coupon.isActive()) {
            boolean confirmed = AlertUtil.confirm("Deactivate this coupon?",
                    coupon.getCode() + " will stop applying at checkout straight away, including "
                            + "for customers who have already entered it in their cart.",
                    "Deactivate");
            if (!confirmed) {
                return;
            }
        }

        try {
            couponService.toggleActive(coupon.getId());
        } catch (AppException e) {
            AlertUtil.error(e);
        }
        render();
    }

    private void openDialog(Coupon existing) {
        CouponDialogController controller = navigator.openDialog(FxmlView.ADMIN_COUPON_DIALOG,
                existing == null ? "Create coupon" : "Edit coupon",
                (CouponDialogController dialog) -> dialog.prepare(existing));

        if (controller != null && controller.isSaved()) {
            render();
        }
    }
}
