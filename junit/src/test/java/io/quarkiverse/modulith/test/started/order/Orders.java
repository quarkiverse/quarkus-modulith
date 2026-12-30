package io.quarkiverse.modulith.test.started.order;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.quarkiverse.modulith.test.started.catalog.Catalog;

@ApplicationScoped
public class Orders {

    @Inject
    Catalog catalog;
}
