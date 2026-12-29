package io.quarkiverse.modulith.moments.deployment;

import java.util.function.BooleanSupplier;

/**
 * Runs a build step only when scheduler jobs publish the passage of time events: {@code quarkus.modulith.moments.enabled}
 * is {@code true} and {@code quarkus.modulith.moments.enable-time-machine} is {@code false}.
 */
class MomentsScheduled implements BooleanSupplier {

    MomentsBuildTimeConfig config;

    @Override
    public boolean getAsBoolean() {
        return config.enabled() && !config.enableTimeMachine();
    }
}
