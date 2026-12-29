package io.quarkiverse.modulith.events.deployment.externalization.fixtures.routing.audit;

import io.quarkiverse.modulith.events.Externalized;

@Externalized("#{'dispatch-' + region}::#{customer?.id}")
public record Dispatched(Customer customer, String region) {
}
