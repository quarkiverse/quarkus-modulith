package io.quarkiverse.modulith.events.fixtures.app.inventory;

import org.springframework.modulith.events.Externalized;

@Externalized(target = "spring-alias")
public record SpringTargetAlias(String sku) {
}
