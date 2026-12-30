package io.quarkiverse.modulith.events.deployment.externalization.fixtures.support;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.event.Observes;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.EventExternalized;

@Singleton
public class ExternalizedEvents {

    private final List<EventExternalized<?, ?>> received = new CopyOnWriteArrayList<>();

    void on(@Observes EventExternalized<?, ?> event) {
        received.add(event);
    }

    public List<EventExternalized<?, ?>> received() {
        return List.copyOf(received);
    }

    public List<Object> brokerResults() {
        return received.stream().<Object> map(EventExternalized::getBrokerResult).toList();
    }

    public void reset() {
        received.clear();
    }
}
