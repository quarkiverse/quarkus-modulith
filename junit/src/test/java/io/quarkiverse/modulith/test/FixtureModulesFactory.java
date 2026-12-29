package io.quarkiverse.modulith.test;

import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ApplicationModulesFactory;

/**
 * Builds the model of an application of test fixtures.
 */
public class FixtureModulesFactory implements ApplicationModulesFactory {

    @Override
    public ApplicationModules of(Class<?> applicationClass) {
        return TestApplicationModules.of(applicationClass);
    }
}
