package io.quarkiverse.modulith.events.jobrunr.deployment.fixtures.support;

import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.EventExternalizationConfiguration;
import io.quarkiverse.modulith.events.jobrunr.deployment.fixtures.shop.order.OrderNoted;

/**
 * Fires events of any type and decides with its own configuration which of them are externalized.
 */
@Singleton
public class OpenExternalization {

    @Inject
    Event<Object> events;

    public void publish(Object event) {
        events.fire(event);
    }

    @Produces
    @Singleton
    EventExternalizationConfiguration configuration() {
        return EventExternalizationConfiguration.externalizing().selectByType(OrderNoted.class).build();
    }
}
