package io.quarkiverse.modulith.it.eventsjsonb;

/**
 * A stored publication as the tests see it.
 *
 * @param serializedEvent the JSON in the publication table
 */
public record PublicationView(String listenerId, String eventType, String status, int attempts, String serializedEvent) {
}
