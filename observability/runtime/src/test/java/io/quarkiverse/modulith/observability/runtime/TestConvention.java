package io.quarkiverse.modulith.observability.runtime;

import java.util.Map;

import io.quarkiverse.modulith.observability.ModuleInvocation;
import io.quarkiverse.modulith.observability.ModulithObservationConvention;

/**
 * A convention that returns fixed values.
 */
record TestConvention(String name, String contextualName, Map<String, String> low, Map<String, String> high)
        implements
            ModulithObservationConvention {

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getContextualName(ModuleInvocation invocation) {
        return contextualName;
    }

    @Override
    public Map<String, String> getLowCardinalityKeyValues(ModuleInvocation invocation) {
        return low;
    }

    @Override
    public Map<String, String> getHighCardinalityKeyValues(ModuleInvocation invocation) {
        return high;
    }
}
