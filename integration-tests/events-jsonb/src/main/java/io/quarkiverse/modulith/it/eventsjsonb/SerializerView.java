package io.quarkiverse.modulith.it.eventsjsonb;

/**
 * @param serializer the class of the application's event serializer
 * @param jacksonPresent whether Jackson's mapper is on the class path
 */
public record SerializerView(String serializer, boolean jacksonPresent) {
}
