package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.List;
import java.util.Optional;

import io.quarkiverse.modulith.events.ExternalizationMode;

record FixedBuildTimeConfig(boolean enabled, ExternalizationMode mode,
        Optional<List<String>> routingAnnotations) implements ExternalizationBuildTimeConfig {

    FixedBuildTimeConfig(boolean enabled, ExternalizationMode mode) {
        this(enabled, mode, Optional.empty());
    }
}
