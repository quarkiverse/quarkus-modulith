package io.quarkiverse.modulith.deployment.model;

import java.util.List;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;
import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;

/**
 * An application that produces the module identifiers itself.
 */
@Singleton
public class OwnModuleIdentifiers {

    @Produces
    @Singleton
    ApplicationModuleIdentifiers identifiers() {
        return ApplicationModuleIdentifiers.of(List.of(ApplicationModuleIdentifier.of("own")));
    }
}
