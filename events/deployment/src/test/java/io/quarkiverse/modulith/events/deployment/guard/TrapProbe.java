package io.quarkiverse.modulith.events.deployment.guard;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Tells whether {@link Trap} was initialized.
 */
public final class TrapProbe {

    public static final AtomicBoolean INITIALIZED = new AtomicBoolean();

    private TrapProbe() {
    }
}
