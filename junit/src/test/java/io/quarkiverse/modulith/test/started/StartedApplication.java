package io.quarkiverse.modulith.test.started;

import io.quarkiverse.modulith.Modulith;

/**
 * Modules: catalog, order (injects a bean of catalog), inventory (only listens to an event of order), shipping
 * (injects a bean of inventory), audit (independent) and the shared module shared.
 */
@Modulith(sharedModules = "shared")
public class StartedApplication {
}
