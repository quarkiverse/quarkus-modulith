package io.quarkiverse.modulith.events.fixtures.app.inventory;

@org.springframework.modulith.events.Externalized("spring-target")
@io.quarkiverse.modulith.events.Externalized("quarkus-target")
@org.jmolecules.event.annotation.Externalized("jmolecules-target")
public record AllAnnotations(String sku) {
}
