package com.foodexpress.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Objects;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Callback;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Owns the primary {@link Stage} and performs every screen change.
 *
 * <p>The navigator is created once by {@code AppConfig} and injected into controllers, so a
 * controller never has to know how scenes are built or where stylesheets live.</p>
 */
public class Navigator {

    private static final Logger log = LoggerFactory.getLogger(Navigator.class);

    /** Minimum usable main-window size required by the specification. */
    public static final double MIN_WIDTH = 1100;
    public static final double MIN_HEIGHT = 700;

    private static final String APP_CSS = "/com/foodexpress/css/app.css";
    private static final String COMPONENTS_CSS = "/com/foodexpress/css/components.css";

    private final Stage primaryStage;
    private Callback<Class<?>, Object> controllerFactory;

    public Navigator(Stage primaryStage) {
        this.primaryStage = Objects.requireNonNull(primaryStage, "primaryStage");
    }

    /**
     * Installs the factory that builds controllers with their dependencies already injected.
     * Called once by {@code AppConfig} immediately after construction.
     */
    public void setControllerFactory(Callback<Class<?>, Object> controllerFactory) {
        this.controllerFactory = controllerFactory;
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    /**
     * Loads a view and makes it the content of the primary stage.
     *
     * @return the controller instance of the newly shown view
     */
    public <C> C navigate(FxmlView view) {
        FXMLLoader loader = newLoader(view);
        Parent root = loadRoot(loader, view);

        Scene scene = primaryStage.getScene();
        if (scene == null) {
            scene = new Scene(root, MIN_WIDTH, MIN_HEIGHT);
            applyStylesheets(scene);
            primaryStage.setScene(scene);
        } else {
            scene.setRoot(root);
        }

        primaryStage.setTitle(view.getTitle());
        if (!primaryStage.isShowing()) {
            primaryStage.show();
        }
        log.debug("Navigated to {}", view);
        return loader.getController();
    }

    /**
     * Switches the primary stage to a full application shell: applies the minimum window size
     * and centres the window. Used when moving from the small auth screens to a dashboard.
     */
    public <C> C navigateToShell(FxmlView view) {
        C controller = navigate(view);
        primaryStage.setMinWidth(MIN_WIDTH);
        primaryStage.setMinHeight(MIN_HEIGHT);
        if (primaryStage.getWidth() < MIN_WIDTH) {
            primaryStage.setWidth(MIN_WIDTH);
        }
        if (primaryStage.getHeight() < MIN_HEIGHT) {
            primaryStage.setHeight(MIN_HEIGHT);
        }
        primaryStage.centerOnScreen();
        return controller;
    }

    /**
     * Opens a view as an application-modal dialog and blocks until it is closed.
     *
     * @return the controller instance, so the caller can read the dialog result
     */
    public <C> C openDialog(FxmlView view, String title) {
        return openDialog(view, title, null);
    }

    /**
     * Opens a modal dialog, configuring its controller before it becomes visible.
     *
     * @param initializer receives the dialog's controller, e.g. to hand it the item to edit
     * @return the controller, so the caller can read the result once the dialog closes
     */
    public <C> C openDialog(FxmlView view, String title, java.util.function.Consumer<C> initializer) {
        FXMLLoader loader = newLoader(view);
        Parent root = loadRoot(loader, view);

        Stage dialog = new Stage();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.initOwner(primaryStage);
        dialog.setTitle(title == null ? view.getTitle() : title);
        dialog.setResizable(false);

        Scene scene = new Scene(root);
        applyStylesheets(scene);
        dialog.setScene(scene);

        C controller = loader.getController();
        if (controller instanceof DialogAware aware) {
            aware.setDialogStage(dialog);
        }
        if (initializer != null && controller != null) {
            initializer.accept(controller);
        }
        dialog.showAndWait();
        return controller;
    }

    /**
     * Loads a view without showing it, for embedding inside another screen's content area.
     *
     * @return the loader, so the caller can reach both the root node and the controller
     */
    public FXMLLoader load(FxmlView view) {
        FXMLLoader loader = newLoader(view);
        loadRoot(loader, view);
        return loader;
    }

    /** Applies both stylesheets to a scene created outside the navigator. */
    public void applyStylesheets(Scene scene) {
        addStylesheet(scene, APP_CSS);
        addStylesheet(scene, COMPONENTS_CSS);
    }

    private void addStylesheet(Scene scene, String path) {
        URL url = Navigator.class.getResource(path);
        if (url == null) {
            log.warn("Stylesheet not found on the classpath: {}", path);
            return;
        }
        String external = url.toExternalForm();
        if (!scene.getStylesheets().contains(external)) {
            scene.getStylesheets().add(external);
        }
    }

    private FXMLLoader newLoader(FxmlView view) {
        URL url = Navigator.class.getResource(view.getPath());
        if (url == null) {
            throw new IllegalStateException("FXML not found on the classpath: " + view.getPath());
        }
        FXMLLoader loader = new FXMLLoader(url);
        if (controllerFactory != null) {
            loader.setControllerFactory(controllerFactory);
        }
        return loader;
    }

    private Parent loadRoot(FXMLLoader loader, FxmlView view) {
        try {
            return loader.load();
        } catch (IOException e) {
            log.error("Failed to load view {}", view, e);
            throw new UncheckedIOException("Failed to load view " + view, e);
        }
    }

    /** Creates an undecorated stage, used by the splash screen. */
    public Stage newUndecoratedStage() {
        Stage stage = new Stage(StageStyle.UNDECORATED);
        stage.initOwner(primaryStage);
        return stage;
    }

    /**
     * Implemented by controllers shown as dialogs so the navigator can hand them their own
     * stage without them having to dig it out of a node hierarchy.
     */
    public interface DialogAware {
        void setDialogStage(Stage stage);
    }
}
