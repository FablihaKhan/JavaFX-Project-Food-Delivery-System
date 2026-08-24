package com.foodexpress;

/**
 * Plain (non {@code Application}) entry point.
 *
 * <p>When the packaged jar is started directly, the JavaFX runtime refuses to launch a class
 * that extends {@link javafx.application.Application} from the classpath. Delegating through
 * this class avoids the "JavaFX runtime components are missing" error, which is why the jar
 * manifest points here while {@code javafx:run} points at {@link Main}.</p>
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Main.main(args);
    }
}
