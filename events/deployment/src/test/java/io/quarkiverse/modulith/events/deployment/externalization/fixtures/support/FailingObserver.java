package io.quarkiverse.modulith.events.deployment.externalization.fixtures.support;

import jakarta.enterprise.event.Observes;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.EventExternalized;

/**
 * An observer of the application that fails for every externalized event.
 */
@Singleton
public class FailingObserver {

    void on(@Observes EventExternalized<?, ?> event) {
        throw new IllegalStateException("observer failed");
    }
}
