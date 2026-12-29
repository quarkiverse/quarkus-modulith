package io.quarkiverse.modulith.observability;

import java.util.Map;

/**
 * Names and tags the observation of module invocations, Spring Modulith's {@code ModulithObservationConvention}: the
 * span and the timer of each call into a module. Declare one CDI bean of this type and override what should differ
 * from the defaults, which are the names and key values Spring Modulith uses. An application with two such beans fails
 * to build.
 * <p>
 * As in a Micrometer observation, the low cardinality key values become tags of the timer and attributes of the span,
 * and the high cardinality key values attributes of the span only. Keep the values of the former few, as each
 * combination is a time series. {@link ModulithSpanCustomizer} beans see the span after the convention was applied.
 * <p>
 * The methods must not return {@code null}, nor maps with {@code null} keys or values: the invocation is then called
 * unobserved and the failure logged.
 */
public interface ModulithObservationConvention {

    /**
     * @return the name of the timer of module invocations, {@link ModulithObservations#MODULE_INVOCATIONS} by default
     */
    default String getName() {
        return ModulithObservations.MODULE_INVOCATIONS;
    }

    /**
     * @return the name of the span of the invocation, {@link ModuleInvocation#contextualName()} by default
     */
    default String getContextualName(ModuleInvocation invocation) {
        return invocation.contextualName();
    }

    /**
     * @return the tags of the timer, which are also attributes of the span,
     *         {@link ModuleInvocation#lowCardinalityKeyValues()} by default
     */
    default Map<String, String> getLowCardinalityKeyValues(ModuleInvocation invocation) {
        return invocation.lowCardinalityKeyValues();
    }

    /**
     * @return the attributes of the span that are no timer tags, {@link ModuleInvocation#highCardinalityKeyValues()}
     *         by default
     */
    default Map<String, String> getHighCardinalityKeyValues(ModuleInvocation invocation) {
        return invocation.highCardinalityKeyValues();
    }
}
