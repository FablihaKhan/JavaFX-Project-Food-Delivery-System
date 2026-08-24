package com.foodexpress.controller.common;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

import com.foodexpress.util.FxmlView;
import com.foodexpress.util.Navigator;

import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Swaps the screen shown inside the dashboard shell.
 *
 * <p>A screen such as the restaurant list needs to open another screen, the restaurant details,
 * without knowing anything about the shell it lives in. It asks this router instead. The router
 * is created once by {@code AppConfig} and handed the shell's content area when a shell
 * loads.</p>
 *
 * <p>It also keeps a small back stack so a details screen can return to the list that opened
 * it.</p>
 */
public class ContentRouter {

    private static final Logger log = LoggerFactory.getLogger(ContentRouter.class);

    /** One entry in the back stack: which screen, with which heading and set-up. */
    private record Destination(FxmlView view, String title, String subtitle,
                               Consumer<Object> initializer) {
    }

    private final Navigator navigator;

    private StackPane contentArea;
    private HBox actionArea;
    private HeaderSink headerSink;
    private Runnable onNavigate;

    private final Deque<Destination> backStack = new ArrayDeque<>();
    private Destination current;

    public ContentRouter(Navigator navigator) {
        this.navigator = navigator;
    }

    /** Called by a shell as it initialises, handing the router its content area. */
    public void attach(StackPane contentArea, HBox actionArea, HeaderSink headerSink) {
        this.contentArea = contentArea;
        this.actionArea = actionArea;
        this.headerSink = headerSink;
        this.backStack.clear();
        this.current = null;
    }

    /** Registers a callback fired after every screen change, used to refresh the sidebar. */
    public void setOnNavigate(Runnable onNavigate) {
        this.onNavigate = onNavigate;
    }

    /** Shows a screen and clears the back stack; used by the sidebar. */
    public <C> C showRoot(FxmlView view, String title, String subtitle) {
        backStack.clear();
        return render(new Destination(view, title, subtitle, null));
    }

    /** Shows a screen, remembering the current one so {@link #back()} can return to it. */
    public <C> C push(FxmlView view, String title, String subtitle) {
        return push(view, title, subtitle, null);
    }

    /**
     * Shows a screen and configures its controller before it is displayed.
     *
     * @param initializer receives the new screen's controller, e.g. to hand it a restaurant id
     */
    @SuppressWarnings("unchecked")
    public <C> C push(FxmlView view, String title, String subtitle, Consumer<C> initializer) {
        if (current != null) {
            backStack.push(current);
        }
        return render(new Destination(view, title, subtitle, (Consumer<Object>) initializer));
    }

    /** Returns to the previous screen. Does nothing when there is nothing to go back to. */
    public void back() {
        if (backStack.isEmpty()) {
            return;
        }
        render(backStack.pop());
    }

    public boolean canGoBack() {
        return !backStack.isEmpty();
    }

    /** Reloads the current screen, used after an action changes what it shows. */
    public void refresh() {
        if (current != null) {
            render(current);
        }
    }

    /** Replaces the heading shown in the top bar without changing the screen. */
    public void setHeader(String title, String subtitle) {
        if (headerSink != null) {
            headerSink.setHeader(title, subtitle);
        }
    }

    /** Adds a button to the top bar's action area for the current screen. */
    public void addTopBarAction(Node action) {
        if (actionArea != null) {
            actionArea.getChildren().add(action);
        }
    }

    @SuppressWarnings("unchecked")
    private <C> C render(Destination destination) {
        if (contentArea == null) {
            throw new IllegalStateException("The content router has no shell attached");
        }

        setHeader(destination.title(), destination.subtitle());
        if (actionArea != null) {
            actionArea.getChildren().clear();
        }

        try {
            FXMLLoader loader = navigator.load(destination.view());
            Object controller = loader.getController();
            if (destination.initializer() != null && controller != null) {
                destination.initializer().accept(controller);
            }
            contentArea.getChildren().setAll((Node) loader.getRoot());
            current = destination;
            if (onNavigate != null) {
                onNavigate.run();
            }
            return (C) controller;
        } catch (RuntimeException e) {
            log.error("Failed to open {}", destination.view(), e);
            contentArea.getChildren().setAll(UiFactory.errorState(
                    "Could not open this screen",
                    "The screen failed to load. The rest of the application is unaffected."));
            return null;
        }
    }

    /** Implemented by a shell so the router can update its heading. */
    public interface HeaderSink {
        void setHeader(String title, String subtitle);
    }
}
