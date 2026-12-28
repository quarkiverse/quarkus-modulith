package io.quarkiverse.modulith.deployment.fixtures.model.springinit.beta;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.ApplicationModuleInitializer;
import io.quarkiverse.modulith.deployment.fixtures.model.springinit.Calls;

/**
 * Implements the deprecated Quarkus Modulith interface, which extends Spring Modulith's, so it runs once.
 */
@Singleton
public class BetaInitializer implements ApplicationModuleInitializer {

    @Override
    public void initialize() {
        Calls.CALLS.add("beta");
    }
}
