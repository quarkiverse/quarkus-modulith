package io.quarkiverse.modulith.test;

import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ApplicationModulesFactory;

public class BrokenModulesFactory implements ApplicationModulesFactory {

    @Override
    public ApplicationModules of(Class<?> applicationClass) {
        throw new IllegalStateException("no model for " + applicationClass.getSimpleName());
    }
}
