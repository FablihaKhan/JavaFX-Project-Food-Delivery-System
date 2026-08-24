package com.foodexpress.data;

import com.foodexpress.util.IdGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Restores the application to its exact starting dataset.
 *
 * <p>Used at startup, by the admin's "Reset demo data" action, and by tests that need a clean
 * fixture. The reset is done in three steps so a reset run is indistinguishable from a fresh
 * launch:</p>
 *
 * <ol>
 *   <li>every collection in {@link DemoDataStore} is emptied,</li>
 *   <li>every id sequence in {@link IdGenerator} is rewound to its starting value,</li>
 *   <li>{@link DemoDataLoader#load()} rebuilds the data.</li>
 * </ol>
 *
 * <p>The {@code ObservableList} instances are cleared rather than replaced, so screens that
 * are already bound to them keep working and refresh themselves.</p>
 */
public class DemoDataResetter {

    private static final Logger log = LoggerFactory.getLogger(DemoDataResetter.class);

    private final DemoDataStore store;
    private final DemoDataLoader loader;
    private final IdGenerator ids;

    public DemoDataResetter(DemoDataStore store, DemoDataLoader loader, IdGenerator ids) {
        this.store = store;
        this.loader = loader;
        this.ids = ids;
    }

    /** Clears everything and reloads the original demo data. */
    public void reset() {
        log.info("Resetting demo data");
        store.clearAll();
        ids.reset();
        loader.load();
        log.info("Demo data reset complete");
    }

    /**
     * Loads the demo data for the first time.
     *
     * <p>Identical to {@link #reset()} in effect; it exists so the startup call reads as what
     * it is rather than as a reset of nothing.</p>
     */
    public void loadInitialData() {
        reset();
    }
}
