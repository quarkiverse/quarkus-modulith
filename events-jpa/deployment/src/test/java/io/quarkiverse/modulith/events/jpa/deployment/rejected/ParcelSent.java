package io.quarkiverse.modulith.events.jpa.deployment.rejected;

import io.quarkiverse.modulith.events.Externalized;

@Externalized("parcels::{event.id}")
public record ParcelSent(String id) {
}
