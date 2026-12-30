package io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped;

/**
 * What goes over the wire. It has none of the members the routing expressions of the event read.
 */
public record CustomerMessage(String text) {
}
