package io.quarkiverse.modulith.it.flyway.shipping.tracking;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.quarkiverse.modulith.it.flyway.shipping.Shipping;

/**
 * Owns the tracking events table, which refers to the shipments of the enclosing module.
 */
@ApplicationScoped
public class Tracking {

    @Inject
    Shipping shipping;

    public String table() {
        return "tracking_events of " + shipping.table();
    }
}
