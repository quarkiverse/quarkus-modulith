package io.quarkiverse.modulith.observability.runtime;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * The meters of module invocations.
 */
@ConfigMapping(prefix = "quarkus.modulith.observability.metrics.invocations")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface InvocationMetricsConfig {

    /**
     * Whether to count and time the module invocations that are running with a long task timer named after the
     * invocation timer plus {@code .active}, so {@code module.invocations.active} by default, the counterpart of
     * Spring Boot's {@code management.metrics.observations.include-active-long-task-timer}. Off by default as there.
     */
    @WithDefault("false")
    boolean includeActiveLongTaskTimer();
}
