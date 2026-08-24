package com.foodexpress.controller.auth;

import com.foodexpress.util.FxmlView;
import com.foodexpress.util.Navigator;

import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Startup screen.
 *
 * <p>The demo data is already in memory by the time this screen appears, so the short delay
 * here exists only to show the branding and to demonstrate the JavaFX {@link Task} pattern for
 * a simulated long-running operation. The UI thread is never blocked.</p>
 */
public class SplashController {

    private static final Logger log = LoggerFactory.getLogger(SplashController.class);

    private static final String[] STEPS = {
            "Loading demo accounts...",
            "Loading restaurants and menus...",
            "Loading coupons and orders...",
            "Preparing dashboards...",
            "Ready"
    };

    private static final long STEP_DELAY_MS = 260;

    private final Navigator navigator;

    @FXML private ProgressBar progressBar;
    @FXML private Label statusLabel;

    public SplashController(Navigator navigator) {
        this.navigator = navigator;
    }

    @FXML
    private void initialize() {
        Task<Void> startup = new Task<>() {
            @Override
            protected Void call() throws InterruptedException {
                for (int i = 0; i < STEPS.length; i++) {
                    updateMessage(STEPS[i]);
                    updateProgress(i + 1, STEPS.length);
                    Thread.sleep(STEP_DELAY_MS);
                }
                return null;
            }
        };

        progressBar.progressProperty().bind(startup.progressProperty());
        statusLabel.textProperty().bind(startup.messageProperty());

        startup.setOnSucceeded(event -> {
            progressBar.progressProperty().unbind();
            statusLabel.textProperty().unbind();
            navigator.navigate(FxmlView.LOGIN);
        });

        startup.setOnFailed(event -> {
            log.error("Splash startup task failed", startup.getException());
            progressBar.progressProperty().unbind();
            statusLabel.textProperty().unbind();
            navigator.navigate(FxmlView.LOGIN);
        });

        Thread thread = new Thread(startup, "foodexpress-startup");
        thread.setDaemon(true);
        thread.start();
    }
}
