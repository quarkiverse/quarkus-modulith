package io.quarkiverse.modulith.events.jpa.deployment.rejected;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

/**
 * A broker that never takes the messages whose target ends with {@code oversized}.
 */
@Singleton
public class RejectingTransport implements EventExternalizationTransport {

    public final List<String> targets = new CopyOnWriteArrayList<>();

    @Override
    public CompletionStage<?> externalize(Object payload, RoutingTarget target, Map<String, Object> headers) {
        targets.add(target.toString());
        return target.toString().endsWith("oversized")
                ? CompletableFuture.failedFuture(new IllegalStateException("message too large"))
                : CompletableFuture.completedFuture("ack");
    }
}
