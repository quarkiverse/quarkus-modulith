package io.quarkiverse.modulith.it.springcompat.queue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

/**
 * The transport of the application: it keeps what it was asked to send, as {@code target::key=payload}.
 */
@Singleton
public class SentMessages implements EventExternalizationTransport {

    private final List<String> sent = new CopyOnWriteArrayList<>();

    @Override
    public CompletionStage<?> externalize(Object payload, RoutingTarget target, Map<String, Object> headers) {
        sent.add(target + "=" + payload);
        return CompletableFuture.completedFuture(sent.size());
    }

    public List<String> sent() {
        return List.copyOf(sent);
    }
}
