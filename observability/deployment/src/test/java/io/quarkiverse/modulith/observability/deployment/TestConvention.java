package io.quarkiverse.modulith.observability.deployment;

import java.util.Map;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.observability.ModuleInvocation;
import io.quarkiverse.modulith.observability.ModulithObservationConvention;

/**
 * Names and tags the observations of the test application its own way.
 */
@Singleton
public class TestConvention implements ModulithObservationConvention {

    @Override
    public String getName() {
        return "app.module.calls";
    }

    @Override
    public String getContextualName(ModuleInvocation invocation) {
        return invocation.moduleIdentifier() + ":" + invocation.method();
    }

    @Override
    public Map<String, String> getLowCardinalityKeyValues(ModuleInvocation invocation) {
        return Map.of("app.module", invocation.moduleIdentifier());
    }

    @Override
    public Map<String, String> getHighCardinalityKeyValues(ModuleInvocation invocation) {
        return Map.of("app.method", invocation.method());
    }
}
