package io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped;

import io.quarkiverse.modulith.events.Externalized;

@Externalized("#{#this.customer().region()}-customers::#{@customerKeys.of(#this)}")
public record CustomerRegistered(Customer customer) {
}
