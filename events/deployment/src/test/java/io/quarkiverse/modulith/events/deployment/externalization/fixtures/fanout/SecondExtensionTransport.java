package io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Reserve;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

/**
 * Declared like the transport of a transport extension: a reserve bean of priority 0.
 */
@Singleton
@Reserve
@Priority(0)
public class SecondExtensionTransport implements EventExternalizationTransport {

    @Inject
    Brokers brokers;

    @Override
    public CompletionStage<?> externalize(Object payload, RoutingTarget target, Map<String, Object> headers) {
        return brokers.send("second", payload)
                ? CompletableFuture.completedFuture("second-ack")
                : CompletableFuture.failedFuture(new IllegalStateException("second broker down"));
    }
}
