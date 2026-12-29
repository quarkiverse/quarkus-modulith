package io.quarkiverse.modulith.it.externalizationpulsar.order;

import io.quarkiverse.modulith.events.Externalized;

@Externalized("{event.region}-orders::{event.id}")
public record OrderRerouted(String region, String id) {
}
