package io.quarkiverse.modulith.events.jobrunr.runtime.types;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Records which of the test types ran their static initializer.
 */
public final class Initialization {

    private static final List<String> INITIALIZED = new CopyOnWriteArrayList<>();

    private Initialization() {
    }

    static void record(String type) {
        INITIALIZED.add(type);
    }

    public static List<String> initialized() {
        return List.copyOf(INITIALIZED);
    }
}
