package io.quarkiverse.modulith.it.eventsjsonb;

/**
 * @param json what the event serializer wrote
 * @param readBack whether reading the JSON gave an equal moment
 */
public record MomentView(String type, String json, boolean readBack) {
}
