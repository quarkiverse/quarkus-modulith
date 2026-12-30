package io.quarkiverse.modulith.test.started.inventory;

import jakarta.enterprise.context.ApplicationScoped;

import io.quarkiverse.modulith.ApplicationModuleListener;
import io.quarkiverse.modulith.test.started.order.OrderPlaced;

@ApplicationScoped
public class Inventory {

    @ApplicationModuleListener
    void on(OrderPlaced event) {
    }
}
