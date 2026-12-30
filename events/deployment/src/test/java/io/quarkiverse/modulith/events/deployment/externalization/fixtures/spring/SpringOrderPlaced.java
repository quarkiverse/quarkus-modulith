package io.quarkiverse.modulith.events.deployment.externalization.fixtures.spring;

import org.springframework.modulith.events.Externalized;

@Externalized("spring-orders::#{#this.id()}")
public record SpringOrderPlaced(String id) {
}
