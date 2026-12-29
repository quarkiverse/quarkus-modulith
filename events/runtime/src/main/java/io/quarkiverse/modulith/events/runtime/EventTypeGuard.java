package io.quarkiverse.modulith.events.runtime;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.jboss.logging.Logger;

import io.quarkiverse.modulith.events.config.EventSerializationConfig;
import io.quarkiverse.modulith.events.spi.EventTypeNames;

/**
 * Decides whether the type stored with an event publication may be handed to the event serializer. The store is
 * outside the application's control, and without this check whoever can write a row could make the serializer bind
 * JSON to any class on the class path. Only types a listener of the application takes, and their subtypes, are
 * legitimate: the registry never stores a publication of another type. Only the type of the event itself is checked,
 * what the serializer binds inside it is up to the serializer's configuration.
 */
@Singleton
public class EventTypeGuard {

    private static final Logger LOG = Logger.getLogger(EventTypeGuard.class);

    private final boolean restricted;
    private final Set<String> allowed;
    private final Set<String> reported = ConcurrentHashMap.newKeySet();

    @Inject
    public EventTypeGuard(ListenedEventTypes listened, EventSerializationConfig config) {
        this.restricted = config.restrictTypes();
        this.allowed = Stream.concat(listened.names().stream(), config.additionalTypes().orElse(List.of()).stream())
                .map(String::strip)
                .collect(Collectors.toUnmodifiableSet());
        if (restricted && allowed.contains(Object.class.getName())) {
            LOG.warn("java.lang.Object is among the accepted event types (a listener, event externalization or"
                    + " additional-types), so every stored event type is read:"
                    + " quarkus.modulith.events.serialization.restrict-types has no effect");
        }
    }

    /**
     * @param publication the publication the type belongs to, for the messages
     * @param type the loaded class of the stored event; it is not initialized by this check
     * @throws IllegalStateException if the type is none a listener takes, after logging a warning that names the
     *         publication and the type, once per type
     */
    public void check(UUID publication, Class<?> type) {
        if (!restricted || allowed.stream().anyMatch(name -> EventTypeNames.isSubtype(type, name))) {
            return;
        }
        if (reported.add(type.getName())) {
            LOG.warnf("Event type %s of publication %s is not a type a listener of this application takes, so its"
                    + " publications are not read; delete them, or list the type in"
                    + " quarkus.modulith.events.serialization.additional-types if they are legitimate",
                    type.getName(), publication);
        }
        throw new IllegalStateException("Cannot read event publication " + publication + " of type " + type.getName()
                + ": no listener of this application takes this type");
    }
}
