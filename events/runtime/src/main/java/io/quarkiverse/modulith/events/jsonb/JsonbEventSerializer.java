package io.quarkiverse.modulith.events.jsonb;

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Reserve;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.json.JsonException;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbException;

import io.quarkiverse.modulith.events.core.EventSerializer;

/**
 * Serializes events to JSON with the application's {@link Jsonb} of {@code quarkus-jsonb}. A reserve bean, so any
 * other {@link EventSerializer} bean replaces it. The build registers it instead of the Jackson serializer when
 * {@code quarkus.modulith.events.serializer} selects JSON-B.
 */
@Singleton
@Reserve
@Priority(0)
public class JsonbEventSerializer implements EventSerializer {

    @Inject
    Jsonb jsonb;

    @Override
    public Object serialize(Object event) {
        try {
            return jsonb.toJson(event);
        } catch (JsonbException | JsonException e) {
            throw new IllegalArgumentException("Cannot serialize event " + event.getClass().getName(), e);
        }
    }

    @Override
    public <T> T deserialize(Object serialized, Class<T> type) {
        try {
            return jsonb.fromJson(serialized.toString(), type);
        } catch (JsonbException | JsonException e) {
            throw new IllegalStateException("Cannot read an event of type " + type.getName(), e);
        }
    }
}
