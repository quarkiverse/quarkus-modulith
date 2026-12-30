package io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.EventExternalizationConfiguration;

@ApplicationScoped
public class Invoices {

    public static final String PACKAGE = "io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed";

    @Inject
    Event<Invoiced> invoiced;

    public void invoice(Invoiced event) {
        invoiced.fire(event);
    }

    @Produces
    @Singleton
    EventExternalizationConfiguration configuration() {
        return EventExternalizationConfiguration.externalizing().selectAndRoute(Topic.class, Topic::value).build();
    }
}
