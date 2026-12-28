package io.quarkiverse.modulith.deployment.fixtures.model.typedinit.order;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.inject.Typed;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.ApplicationModuleInitializer;

/**
 * Restricts its bean types to the deprecated Quarkus Modulith interface, so a lookup by Spring Modulith's interface
 * does not find it.
 */
@Singleton
@Typed(ApplicationModuleInitializer.class)
public class TypedOrderInitializer implements ApplicationModuleInitializer {

    public static final List<String> CALLS = new CopyOnWriteArrayList<>();

    @Override
    public void initialize() {
        CALLS.add("typed order");
    }
}
