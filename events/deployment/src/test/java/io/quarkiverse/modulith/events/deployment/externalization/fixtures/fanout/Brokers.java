package io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.inject.Singleton;

/**
 * Records what each test transport was asked to send, and which of them are down.
 */
@Singleton
public class Brokers {

    private final List<String> sent = new CopyOnWriteArrayList<>();
    private final Set<String> down = ConcurrentHashMap.newKeySet();

    boolean send(String broker, Object payload) {
        if (down.contains(broker)) {
            return false;
        }
        sent.add(broker + ":" + payload);
        return true;
    }

    public List<String> sent() {
        return List.copyOf(sent);
    }

    public void down(String broker) {
        down.add(broker);
    }

    public void reset() {
        sent.clear();
        down.clear();
    }
}
