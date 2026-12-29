package io.quarkiverse.modulith.events.runtime;

import java.util.Set;

/**
 * The event types the listeners of the application take, found at build time: module listeners, the CDI observers the
 * registry delivers and event externalization. Exposed as a synthetic bean.
 *
 * @param names the fully qualified names, in the form {@link Class#getName()} returns
 */
public record ListenedEventTypes(Set<String> names) {

    public ListenedEventTypes {
        names = Set.copyOf(names);
    }
}
