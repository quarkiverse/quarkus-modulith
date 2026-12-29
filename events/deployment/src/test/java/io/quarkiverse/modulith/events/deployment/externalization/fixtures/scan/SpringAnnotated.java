package io.quarkiverse.modulith.events.deployment.externalization.fixtures.scan;

import org.springframework.modulith.events.Externalized;

@Externalized("spring::#{#this.id()}")
public record SpringAnnotated(String id) {
}
