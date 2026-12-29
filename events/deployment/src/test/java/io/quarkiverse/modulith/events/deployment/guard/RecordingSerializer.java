package io.quarkiverse.modulith.events.deployment.guard;

import java.util.concurrent.atomic.AtomicInteger;

import io.quarkiverse.modulith.events.core.EventSerializer;

/**
 * Counts the reads it is asked for. Not a bean.
 */
public final class RecordingSerializer implements EventSerializer {

    public final AtomicInteger reads = new AtomicInteger();

    @Override
    public Object serialize(Object event) {
        return String.valueOf(event);
    }

    @Override
    public <T> T deserialize(Object serialized, Class<T> type) {
        reads.incrementAndGet();
        return type.cast(new Invoiced(serialized.toString()));
    }
}
