package io.quarkiverse.modulith.events.deployment.abandon;

import jakarta.annotation.Priority;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.AbandonPolicy;
import io.quarkiverse.modulith.events.EventPublication;
import io.quarkiverse.modulith.events.deployment.memory.Charged;

/**
 * Asked first, because of its higher priority: charges of important customers are retried forever.
 */
@Singleton
@Priority(20)
public class RetainVipPolicy implements AbandonPolicy {

    @Override
    public Decision shouldAbandon(EventPublication publication) {
        return ((Charged) publication.getEvent()).id().startsWith("vip") ? Decision.RETAIN : Decision.DEFAULT;
    }
}
