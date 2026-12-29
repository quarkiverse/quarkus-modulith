package io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

/**
 * A transport the application uses on its own: with a qualifier it is not what externalization injects.
 */
@Singleton
@SideChannel
public class QualifiedTransport implements EventExternalizationTransport {

    @Inject
    Brokers brokers;

    @Override
    public CompletionStage<?> externalize(Object payload, RoutingTarget target, Map<String, Object> headers) {
        brokers.send("qualified", payload);
        return CompletableFuture.completedFuture("qualified-ack");
    }
}
