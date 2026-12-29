package io.quarkiverse.modulith.events.jpa.deployment.rejected;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

@ApplicationScoped
public class ParcelService {

    @Inject
    Event<ParcelSent> sent;

    public void send(String id) {
        sent.fire(new ParcelSent(id));
    }
}
