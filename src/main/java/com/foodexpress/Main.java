package com.foodexpress;

import com.foodexpress.config.AppConfig;
import com.foodexpress.util.AlertUtil;
import com.foodexpress.util.FxmlView;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * JavaFX entry point of FoodExpress.
 *
 * <p>All application data is held in memory for the duration of this process. Nothing is
 * written to disk or to any database, so every change made during a run is discarded when the
 * window is closed.</p>
 */
public class Main extends Application {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    private AppConfig appConfig;

    @Override
    public void init() {
        Thread.setDefaultUncaughtExceptionHandler(this::handleUncaught);
    }

    @Override
    public void start(Stage primaryStage) {
        log.info("Starting FoodExpress");

        appConfig = new AppConfig(primaryStage);

        primaryStage.setTitle("FoodExpress");
        primaryStage.setMinWidth(900);
        primaryStage.setMinHeight(620);

        appConfig.getNavigator().navigate(FxmlView.SPLASH);
        primaryStage.centerOnScreen();

        log.info("FoodExpress started");
    }

    @Override
    public void stop() {
        log.info("FoodExpress stopped - all in-memory demo data discarded");
    }

    private void handleUncaught(Thread thread, Throwable throwable) {
        log.error("Uncaught exception on thread {}", thread.getName(), throwable);
        if (Platform.isFxApplicationThread()) {
            AlertUtil.unexpected(throwable);
        } else {
            Platform.runLater(() -> AlertUtil.unexpected(throwable));
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
