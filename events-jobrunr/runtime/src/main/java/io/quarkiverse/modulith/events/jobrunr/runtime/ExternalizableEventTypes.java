package io.quarkiverse.modulith.events.jobrunr.runtime;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The event types a stored job may name: the types the build found can be externalized, and their subtypes. A job is
 * data read from the job storage, so the type it names is checked before the event is read back. A type that is not
 * allowed is loaded without being initialized, to see whether it is a subtype of an allowed one, and never
 * instantiated.
 */
public class ExternalizableEventTypes {

    private final Set<String> typeNames;

    /**
     * @param typeNames the names of the allowed types, each standing for its subtypes too
     */
    public ExternalizableEventTypes(Collection<String> typeNames) {
        this.typeNames = Set.copyOf(typeNames);
    }

    /**
     * @return the event type of the given name
     * @throws IllegalStateException if the type is not one this application externalizes
     * @throws ClassNotFoundException if no such class exists
     */
    public Class<?> load(String typeName) throws ClassNotFoundException {
        if (Objects.isNull(typeName)) {
            throw new IllegalStateException("The job names no event type, so the event was not read: delete the job in"
                    + " the JobRunr dashboard");
        }
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        Class<?> type = Class.forName(typeName, false, loader);
        if (typeNames.contains(typeName) || typeNames.stream().anyMatch(allowed -> isSupertype(allowed, type, loader))) {
            return type;
        }
        throw new IllegalStateException("The job names the event type " + typeName + ", which is neither an event type"
                + " this application externalizes nor a subtype of one, so the event was not read: delete the job in"
                + " the JobRunr dashboard");
    }

    private static boolean isSupertype(String allowed, Class<?> type, ClassLoader loader) {
        return find(allowed, loader).filter(found -> found.isAssignableFrom(type)).isPresent();
    }

    private static Optional<Class<?>> find(String typeName, ClassLoader loader) {
        try {
            return Optional.of(Class.forName(typeName, false, loader));
        } catch (ClassNotFoundException e) {
            return Optional.empty();
        }
    }
}
