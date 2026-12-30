package io.quarkiverse.modulith.observability.deployment;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.observability.ModulithObservationConvention;

/**
 * A second convention, which an application must not have.
 */
@Singleton
public class OtherConvention implements ModulithObservationConvention {
}
