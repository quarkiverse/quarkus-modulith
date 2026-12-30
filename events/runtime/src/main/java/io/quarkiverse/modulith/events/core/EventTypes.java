package io.quarkiverse.modulith.events.core;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.jboss.logging.Logger;

import io.quarkiverse.modulith.events.runtime.EventTypeGuard;
import io.quarkus.arc.Arc;
import io.quarkus.arc.InstanceHandle;

/**
 * Loads the class of a stored event, for every store. The events deployment module registers every listened type and
 * its known subtypes for reflection, so the classes stored by this application load in native executables too.
 * <p>
 * In a running application the loaded class must be a type a listener takes, or a subtype of one, unless
 * {@code quarkus.modulith.events.serialization.restrict-types} is off: the store is outside the application's control,
 * and the class is handed to the event serializer. The class is checked without being initialized. Outside a running
 * application, as in a plain unit test of a store, every class loads.
 */
public final class EventTypes {

    private static final Logger LOG = Logger.getLogger(EventTypes.class);
    static final Set<String> REPORTED_MISSING = ConcurrentHashMap.newKeySet();
    static final int MAX_REPORTED = 100;
    private static final int MAX_PRINTED_LENGTH = 255;
    private static final Pattern UNPRINTABLE = Pattern.compile("[^A-Za-z0-9_.$\\[;-]");

    private EventTypes() {
    }

    /**
     * Loads through the thread context class loader, or this class's loader on threads without one.
     *
     * @param publication the publication the type belongs to, for the messages
     * @param eventType the fully qualified class name stored with the publication
     * @throws IllegalStateException if the class does not exist anymore or is no type a listener of the application
     *         takes, after logging a warning that names the publication and the type, once per type for the first
     *         {@value #MAX_REPORTED} missing types. The name of a type that does not exist is whatever the store
     *         holds, so the warning and the exception carry it {@linkplain #printable(String) without what could
     *         forge a log line}
     */
    public static Class<?> load(UUID publication, String eventType) {
        ClassLoader loader = Objects.requireNonNullElse(Thread.currentThread().getContextClassLoader(),
                EventTypes.class.getClassLoader());
        Class<?> type;
        try {
            type = Class.forName(eventType, false, loader);
        } catch (ClassNotFoundException e) {
            String printable = printable(eventType);
            if (REPORTED_MISSING.size() < MAX_REPORTED && REPORTED_MISSING.add(printable)) {
                LOG.warnf("Event type %s of publication %s is not on the class path, so its publications cannot be"
                        + " read; delete them or restore the type", printable, publication);
            }
            throw new IllegalStateException("Cannot read event publication " + publication + " of type " + printable,
                    new ClassNotFoundException(printable));
        }
        Optional.ofNullable(Arc.container())
                .map(container -> container.instance(EventTypeGuard.class))
                .ifPresent(guard -> check(guard, publication, type));
        return type;
    }

    /**
     * @return the stored name with only the characters a class name is made of, shortened, and {@code ?} for none:
     *         whoever writes to the store chooses it, and it goes into the log
     */
    public static String printable(String eventType) {
        String stored = Objects.toString(eventType, "?");
        String shortened = stored.length() > MAX_PRINTED_LENGTH ? stored.substring(0, MAX_PRINTED_LENGTH) : stored;
        return UNPRINTABLE.matcher(shortened).replaceAll("?");
    }

    /**
     * Fails closed: an application that removed the guard bean reads no stored event.
     */
    private static void check(InstanceHandle<EventTypeGuard> guard, UUID publication, Class<?> type) {
        if (!guard.isAvailable()) {
            throw new IllegalStateException("Cannot read event publication " + publication + " of type "
                    + type.getName() + ": the bean " + EventTypeGuard.class.getName()
                    + " is not part of the application, do not exclude it");
        }
        guard.get().check(publication, type);
    }
}
