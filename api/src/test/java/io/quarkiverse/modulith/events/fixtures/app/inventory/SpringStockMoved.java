package io.quarkiverse.modulith.events.fixtures.app.inventory;

import org.springframework.modulith.events.Externalized;

@Externalized("spring-stock::#{#this.sku()}")
public record SpringStockMoved(String sku) {
}
