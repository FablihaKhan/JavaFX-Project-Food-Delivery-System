package com.foodexpress.controller.rider;

import com.foodexpress.controller.common.UiFactory;
import com.foodexpress.dto.RiderEarnings;
import com.foodexpress.service.RiderService;
import com.foodexpress.session.SessionManager;
import com.foodexpress.util.DateTimeUtil;
import com.foodexpress.util.MoneyUtil;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

/**
 * The rider's demo earnings.
 *
 * <p>Read-only, and clearly labelled as a simulation: no money changes hands anywhere in this
 * application.</p>
 */
public class EarningsController {

    private final RiderService riderService;
    private final SessionManager session;

    @FXML private Label totalLabel;
    @FXML private Label subtitleLabel;
    @FXML private FlowPane statsPane;
    @FXML private VBox explainerBox;
    @FXML private VBox breakdownBox;

    public EarningsController(RiderService riderService, SessionManager session) {
        this.riderService = riderService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        RiderEarnings earnings = riderService.earningsOf(session.requireRider().getId());

        totalLabel.setText(MoneyUtil.format(earnings.lifetimeEarnings()));
        subtitleLabel.setText("Across " + earnings.lifetimeDeliveries()
                + " completed deliveries. These figures are simulated demo data.");

        renderStats(earnings);
        renderExplainer();
        renderBreakdown(earnings);
    }

    private void renderStats(RiderEarnings earnings) {
        statsPane.getChildren().setAll(
                UiFactory.statTile("Earned this session",
                        MoneyUtil.format(earnings.earnedThisSession()),
                        earnings.deliveriesThisSession() + " deliveries",
                        "stat-tile-accent-green"),
                UiFactory.statTile("Average per delivery",
                        MoneyUtil.format(earnings.averagePerDelivery()),
                        "This session", "stat-tile-accent-blue"),
                UiFactory.statTile("Average time",
                        earnings.averageMinutes() == 0 ? "-"
                                : DateTimeUtil.minutesLabel(earnings.averageMinutes()),
                        "Accept to delivered", "stat-tile-accent-amber"),
                UiFactory.statTile("Active deliveries",
                        String.valueOf(earnings.activeDeliveries()),
                        earnings.hasActiveDelivery() ? "In progress now" : "Nothing in hand",
                        "stat-tile-accent-brand"),
                UiFactory.statTile("Rating",
                        earnings.ratingCount() == 0 ? "-"
                                : String.format("%.1f", earnings.rating()),
                        earnings.ratingCount() + " customer reviews", null));
    }

    private void renderExplainer() {
        explainerBox.getChildren().setAll(
                UiFactory.summaryRow("Base", "The order's delivery fee", false),
                UiFactory.summaryRow("Bonus", "A flat BDT 20.00 per delivery", false),
                UiFactory.summaryRow("Free-delivery orders",
                        "A minimum base of BDT 40.00 still applies", false),
                UiFactory.divider(),
                UiFactory.muted("Earnings are credited when you mark an order delivered. "
                        + "Nothing here involves real money."));
    }

    private void renderBreakdown(RiderEarnings earnings) {
        breakdownBox.getChildren().setAll(
                UiFactory.summaryRow("Deliveries completed",
                        String.valueOf(earnings.deliveriesThisSession()), false),
                UiFactory.summaryRow("Earned",
                        MoneyUtil.format(earnings.earnedThisSession()), true),
                UiFactory.divider(),
                UiFactory.summaryRow("Lifetime deliveries",
                        String.valueOf(earnings.lifetimeDeliveries()), false),
                UiFactory.totalRow("Lifetime balance",
                        MoneyUtil.format(earnings.lifetimeEarnings())));
    }
}
