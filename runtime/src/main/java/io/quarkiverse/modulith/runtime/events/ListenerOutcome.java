package io.quarkiverse.modulith.runtime.events;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * How a call of a listener ended, as far as its event publication is concerned.
 *
 * @param completed whether the publication was marked completed in the listener's transaction
 * @param pending the result of the listener when it decides later whether the publication is completed or failed
 */
record ListenerOutcome(boolean completed, Optional<CompletableFuture<Object>> pending) {

    /**
     * The listener returned and the publication is not marked completed yet.
     */
    static final ListenerOutcome RETURNED = new ListenerOutcome(false, Optional.empty());

    /**
     * The listener returned and the publication was marked completed in its transaction.
     */
    static final ListenerOutcome COMPLETED = new ListenerOutcome(true, Optional.empty());

    static ListenerOutcome pending(CompletableFuture<Object> result) {
        return new ListenerOutcome(false, Optional.of(result));
    }
}
