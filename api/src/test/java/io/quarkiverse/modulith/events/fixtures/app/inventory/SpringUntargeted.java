package io.quarkiverse.modulith.events.fixtures.app.inventory;

import org.springframework.modulith.events.Externalized;

@Externalized
public record SpringUntargeted(String sku) {
}
