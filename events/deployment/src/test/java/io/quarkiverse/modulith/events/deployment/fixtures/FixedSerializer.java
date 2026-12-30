package io.quarkiverse.modulith.events.deployment.fixtures;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.core.EventSerializer;

/**
 * An application's own serializer.
 */
@Singleton
public class FixedSerializer implements EventSerializer {

    @Override
    public Object serialize(Object event) {
        return "fixed";
    }

    @Override
    public <T> T deserialize(Object serialized, Class<T> type) {
        return type.cast(new Shipped(serialized.toString(), 0));
    }
}
