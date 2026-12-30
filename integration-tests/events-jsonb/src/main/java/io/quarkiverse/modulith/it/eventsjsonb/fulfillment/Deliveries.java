package io.quarkiverse.modulith.it.eventsjsonb.fulfillment;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.inject.Singleton;

/**
 * What the listeners received, as text, and how many of the next deliveries fail.
 */
@Singleton
public class Deliveries {

    private final List<String> received = new CopyOnWriteArrayList<>();
    private final AtomicInteger failures = new AtomicInteger();

    void accept(Object event) {
        if (failures.getAndUpdate(left -> Math.max(0, left - 1)) > 0) {
            throw new IllegalStateException("The delivery fails on purpose");
        }
        received.add(event.toString());
    }

    public List<String> received() {
        return List.copyOf(received);
    }

    public void failNext(int deliveries) {
        failures.set(deliveries);
    }

    public void clear() {
        received.clear();
        failures.set(0);
    }
}
