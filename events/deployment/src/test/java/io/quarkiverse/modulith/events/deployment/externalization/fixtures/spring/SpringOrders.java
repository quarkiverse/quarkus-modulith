package io.quarkiverse.modulith.events.deployment.externalization.fixtures.spring;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

@ApplicationScoped
public class SpringOrders {

    @Inject
    Event<SpringOrderPlaced> placed;

    @Inject
    Event<SpringOrderShipped> shipped;

    public void place(SpringOrderPlaced event) {
        placed.fire(event);
    }

    public void ship(SpringOrderShipped event) {
        shipped.fire(event);
    }
}
