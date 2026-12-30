package io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

/**
 * A transport bean of the application.
 */
@Singleton
public class OtherApplicationTransport implements EventExternalizationTransport {

    @Inject
    Brokers brokers;

    @Override
    public CompletionStage<?> externalize(Object payload, RoutingTarget target, Map<String, Object> headers) {
        brokers.send("OtherApplicationTransport", payload);
        return CompletableFuture.completedFuture("OtherApplicationTransport-ack");
    }
}
