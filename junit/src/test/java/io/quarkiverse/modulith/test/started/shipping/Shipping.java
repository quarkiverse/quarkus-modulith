package io.quarkiverse.modulith.test.started.shipping;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.quarkiverse.modulith.test.started.inventory.Inventory;

@ApplicationScoped
public class Shipping {

    @Inject
    Inventory inventory;
}
