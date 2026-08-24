package com.foodexpress.controller.common;

import java.util.List;

import com.foodexpress.model.Notification;
import com.foodexpress.service.NotificationService;
import com.foodexpress.session.SessionManager;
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
 * The signed-in user's notification inbox.
 *
 * <p>Shared by every role: the notifications a customer, manager, rider or admin receives are
 * the same kind of record, so one screen serves them all.</p>
 */
public class NotificationsController {

    private final NotificationService notificationService;
    private final SessionManager session;

    @FXML private Label countLabel;
    @FXML private Button markAllButton;
    @FXML private VBox notificationsBox;
    @FXML private ScrollPane listScroll;
    @FXML private StackPane statePane;

    public NotificationsController(NotificationService notificationService,
                                   SessionManager session) {
        this.notificationService = notificationService;
        this.session = session;
    }

    @FXML
    private void initialize() {
        markAllButton.setOnAction(event -> {
            notificationService.markAllRead(session.requireCurrentUserId());
            render();
        });
        render();
    }

    private void render() {
        long userId = session.requireCurrentUserId();
        List<Notification> notifications = notificationService.inboxOf(userId);
        long unread = notificationService.unreadCount(userId);

        countLabel.setText(notifications.size() + (notifications.size() == 1
                ? " notification" : " notifications")
                + (unread == 0 ? "" : "  ·  " + unread + " unread"));
        markAllButton.setDisable(unread == 0);

        notificationsBox.getChildren().clear();
        notifications.forEach(n -> notificationsBox.getChildren().add(row(n)));

        boolean empty = notifications.isEmpty();
        statePane.setVisible(empty);
        statePane.setManaged(empty);
        listScroll.setVisible(!empty);
        listScroll.setManaged(!empty);

        if (empty) {
            statePane.getChildren().setAll(UiFactory.emptyState("🔔", "No notifications",
                    "Updates about your orders and account will appear here."));
        }
    }

    private HBox row(Notification notification) {
        HBox card = new HBox(12);
        card.getStyleClass().add("notification-row");
        if (!notification.isRead()) {
            card.getStyleClass().add("unread");
        }
        card.setAlignment(Pos.CENTER_LEFT);

        StackPane icon = new StackPane(new Label(notification.getType().getGlyph()));
        icon.getStyleClass().addAll("item-thumb", "item-thumb-small");

        VBox details = new VBox(3);
        javafx.scene.layout.HBox.setHgrow(details, javafx.scene.layout.Priority.ALWAYS);

        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(notification.getTitle());
        title.getStyleClass().add("notification-title");
        header.getChildren().add(title);
        if (!notification.isRead()) {
            StackPane dot = new StackPane();
            dot.getStyleClass().add("notification-dot");
            header.getChildren().add(dot);
        }

        Label message = new Label(notification.getMessage());
        message.getStyleClass().add("notification-body");
        message.setWrapText(true);

        details.getChildren().addAll(header, message,
                UiFactory.faint(notification.getType().getLabel() + "  ·  "
                        + DateTimeUtil.relative(notification.getCreatedAt())));

        card.getChildren().addAll(icon, details);

        if (!notification.isRead()) {
            Button markRead = new Button("Mark read");
            markRead.getStyleClass().addAll("button", "btn-ghost", "btn-small");
            markRead.setOnAction(event -> {
                notificationService.markRead(notification.getId());
                render();
            });
            card.getChildren().add(markRead);
        }

        return card;
    }
}
