package io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.EventExternalizationConfiguration;

@ApplicationScoped
public class Customers {

    public static final String PACKAGE = "io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped";

    @Inject
    Event<CustomerRegistered> registered;

    public void register(CustomerRegistered event) {
        registered.fire(event);
    }

    @Produces
    @Singleton
    EventExternalizationConfiguration configuration() {
        return EventExternalizationConfiguration.defaults(PACKAGE)
                .mapping(CustomerRegistered.class, event -> new CustomerMessage("registered " + event.customer().id()))
                .build();
    }
}
