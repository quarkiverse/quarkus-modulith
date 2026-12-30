package io.quarkiverse.modulith.events.deployment.abandon;

import jakarta.annotation.Priority;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.AbandonPolicy;
import io.quarkiverse.modulith.events.EventPublication;
import io.quarkiverse.modulith.events.deployment.memory.Charged;

/**
 * Asked second: gives up at the first failure on charges that are not worth another attempt. It would give up on the
 * important ones too, were it asked about them.
 */
@Singleton
@Priority(10)
public class AbandonAtOncePolicy implements AbandonPolicy {

    @Override
    public Decision shouldAbandon(EventPublication publication) {
        String id = ((Charged) publication.getEvent()).id();
        return id.startsWith("spam") || id.startsWith("vip") ? Decision.ABANDON : Decision.DEFAULT;
    }
}
