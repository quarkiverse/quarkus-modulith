package io.quarkiverse.modulith.observability.runtime;

import java.util.Map;
import java.util.Objects;

import io.quarkiverse.modulith.observability.ModuleInvocation;
import io.quarkiverse.modulith.observability.ModulithObservationConvention;

/**
 * What the {@link ModulithObservationConvention} says about one module invocation, checked: an observer never sees a
 * {@code null} name, key or value.
 *
 * @param name the timer name
 * @param contextualName the span name
 * @param lowCardinality the timer tags, which are span attributes too
 * @param highCardinality the other span attributes
 */
record ObservedInvocation(String name, String contextualName, Map<String, String> lowCardinality,
        Map<String, String> highCardinality) {

    /**
     * @throws IllegalStateException when the convention returns {@code null}, or a map with a {@code null} key or
     *         value
     */
    static ObservedInvocation of(ModulithObservationConvention convention, ModuleInvocation invocation) {
        return new ObservedInvocation(
                checked(convention, "getName", convention.getName()),
                checked(convention, "getContextualName", convention.getContextualName(invocation)),
                checked(convention, "getLowCardinalityKeyValues", convention.getLowCardinalityKeyValues(invocation)),
                checked(convention, "getHighCardinalityKeyValues", convention.getHighCardinalityKeyValues(invocation)));
    }

    private static String checked(ModulithObservationConvention convention, String method, String value) {
        if (Objects.isNull(value)) {
            throw new IllegalStateException(convention.getClass().getName() + "." + method + " returned null");
        }
        return value;
    }

    private static Map<String, String> checked(ModulithObservationConvention convention, String method,
            Map<String, String> values) {
        if (Objects.isNull(values)) {
            throw new IllegalStateException(convention.getClass().getName() + "." + method + " returned null");
        }
        values.forEach((key, value) -> {
            if (Objects.isNull(key) || Objects.isNull(value)) {
                throw new IllegalStateException(convention.getClass().getName() + "." + method
                        + " returned a null key or value");
            }
        });
        return values;
    }
}
