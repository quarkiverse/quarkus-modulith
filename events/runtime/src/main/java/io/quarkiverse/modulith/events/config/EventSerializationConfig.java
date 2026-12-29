package io.quarkiverse.modulith.events.config;

import java.util.List;
import java.util.Optional;

import io.quarkus.runtime.annotations.ConfigPhase;
import io.quarkus.runtime.annotations.ConfigRoot;
import io.smallrye.config.ConfigMapping;
import io.smallrye.config.WithDefault;

/**
 * How stored events are read back.
 */
@ConfigMapping(prefix = "quarkus.modulith.events.serialization")
@ConfigRoot(phase = ConfigPhase.RUN_TIME)
public interface EventSerializationConfig {

    /**
     * Whether a stored event may only be read when its type is one a listener of this application takes: the event
     * type of an {@code @ApplicationModuleListener} method, of a CDI observer the registry delivers, or of event
     * externalization, or a subtype of one of them. A publication of any other type is not deserialized and fails like
     * one whose class is missing, so whoever can write to the publication store cannot make the application bind JSON
     * to an arbitrary class as the event. A listener of {@code Object} or of an interface accepts every type that
     * extends or implements it, and so does an {@code EventExternalizationConfiguration} bean of the application
     * together with a bean that injects {@code Event<Object>}: a warning at first use says when every type is
     * accepted. Read when the first stored event is read.
     */
    @WithDefault("true")
    boolean restrictTypes();

    /**
     * Fully qualified names of types that may be read besides the listened ones, with their subtypes, when
     * {@code restrict-types} is on. For publications no current listener takes, such as the completed publications of a
     * listener that was removed or publications another application stores in the same table. Read when the first
     * stored event is read.
     */
    Optional<List<String>> additionalTypes();
}
