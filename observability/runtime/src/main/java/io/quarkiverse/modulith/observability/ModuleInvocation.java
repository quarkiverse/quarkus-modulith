package io.quarkiverse.modulith.observability;

import java.util.Map;

/**
 * A call into an application module from outside it, the counterpart of Spring Modulith's {@code ModulithContext}.
 *
 * @param moduleIdentifier the identifier of the invoked module
 * @param moduleName the display name of the invoked module
 * @param method the name of the invoked method
 * @param invocationType {@code event-listener} for event listener methods, {@code bean} otherwise
 * @param contextualName the span name: {@code <module name> > <abbreviated type>.<method>(<parameters>)}
 */
public record ModuleInvocation(String moduleIdentifier, String moduleName, String method, String invocationType,
        String contextualName) {

    /**
     * @return whether the invoked method is an event listener method
     */
    public boolean isEventListener() {
        return "event-listener".equals(invocationType);
    }

    /**
     * @return the default key values with few distinct values, Spring Modulith's
     *         {@code ModulithContext.getLowCardinalityValues()}: {@link ModulithObservations#MODULE_IDENTIFIER},
     *         {@link ModulithObservations#MODULE_NAME} and {@link ModulithObservations#INVOCATION_TYPE}
     */
    public Map<String, String> lowCardinalityKeyValues() {
        return Map.of(ModulithObservations.MODULE_IDENTIFIER, moduleIdentifier, ModulithObservations.MODULE_NAME,
                moduleName, ModulithObservations.INVOCATION_TYPE, invocationType);
    }

    /**
     * @return the default key values with many distinct values, Spring Modulith's
     *         {@code ModulithContext.getHighCardinalityValues()}: {@link ModulithObservations#MODULE_METHOD}
     */
    public Map<String, String> highCardinalityKeyValues() {
        return Map.of(ModulithObservations.MODULE_METHOD, method);
    }
}
