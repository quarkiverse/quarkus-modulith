package io.quarkiverse.modulith.events.deployment.externalization.fixtures.spring;

import org.springframework.modulith.events.Externalized;

@Externalized
public record SpringOrderShipped(String id) {
}
