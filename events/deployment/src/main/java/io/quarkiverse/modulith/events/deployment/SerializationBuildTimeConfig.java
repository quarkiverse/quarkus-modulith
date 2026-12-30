package io.quarkiverse.modulith.events.deployment;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * Build-time settings of event serialization. They decide which serializer bean the build registers.
 */
@ConfigMapping(prefix = "quarkus.modulith.events")
@ConfigRoot(phase = ConfigPhase.BUILD_TIME)
public interface SerializationBuildTimeConfig {

    /**
     * The JSON library of the default {@code EventSerializer}: {@code auto} uses Jackson when {@code quarkus-jackson}
     * is part of the application and otherwise JSON-B ({@code quarkus-jsonb}), {@code jackson} and {@code jsonb} name
     * one, and the build fails when its extension is missing. The two write different JSON for the same event, so
     * complete or delete the stored publications before changing the serializer of an application. An
     * {@code EventSerializer} bean of the application replaces the default whatever this says.
     */
    @WithDefault("auto")
    EventSerializerKind serializer();
}
