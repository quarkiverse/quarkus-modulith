package io.quarkiverse.modulith.observability.runtime;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.observability.ModulithObservationConvention;
import io.quarkus.arc.DefaultBean;

/**
 * The names and key values of Spring Modulith, used unless the application declares a
 * {@link ModulithObservationConvention} bean.
 */
@DefaultBean
@Singleton
public class DefaultModulithObservationConvention implements ModulithObservationConvention {
}
