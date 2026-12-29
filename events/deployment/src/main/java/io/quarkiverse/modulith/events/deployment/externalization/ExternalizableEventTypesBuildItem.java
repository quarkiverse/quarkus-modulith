package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.Set;

import io.quarkus.builder.item.SimpleBuildItem;

/**
 * The event types whose instances, and those of their subtypes, can be externalized in this application: the types
 * carrying a supported annotation, or, when the application declares its own configuration, every type externalization
 * observes. Extensions that store externalized events outside the event publication registry,
 * such as {@code quarkus-modulith-events-jobrunr}, use it to refuse to load any other type named in what they stored.
 * Empty when externalization is not active.
 */
public final class ExternalizableEventTypesBuildItem extends SimpleBuildItem {

    private static final String OBJECT = Object.class.getName();

    private final Set<String> typeNames;

    public ExternalizableEventTypesBuildItem(Set<String> typeNames) {
        this.typeNames = Set.copyOf(typeNames);
    }

    /**
     * @return the names of the types, each standing for its subtypes too
     */
    public Set<String> getTypeNames() {
        return typeNames;
    }

    /**
     * @return {@code false} when any type can be externalized, because the application fires events through
     *         {@code Event<Object>} and decides what is externalized with a configuration bean of its own
     */
    public boolean isRestricted() {
        return !typeNames.contains(OBJECT);
    }
}
