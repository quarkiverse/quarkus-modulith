package io.quarkiverse.modulith.runtime.model;

import java.util.List;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;
import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;

/**
 * Turns the module identifiers the build recorded into the {@link ApplicationModuleIdentifiers} bean, so that knowing
 * the modules and their order does not take reading the module model.
 */
public final class RecordedModuleIdentifiers {

    private RecordedModuleIdentifiers() {
    }

    /**
     * @param identifiers the identifiers of the modules, in dependency order
     * @return the identifiers, iterating in that order
     */
    public static ApplicationModuleIdentifiers of(List<String> identifiers) {
        return ApplicationModuleIdentifiers.of(identifiers.stream().map(ApplicationModuleIdentifier::of).toList());
    }
}
