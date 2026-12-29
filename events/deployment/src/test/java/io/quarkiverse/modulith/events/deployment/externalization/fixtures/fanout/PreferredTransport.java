package io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Alternative;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

/**
 * The transport the application selects among several with CDI's own means.
 */
@Singleton
@Alternative
@Priority(10)
public class PreferredTransport implements EventExternalizationTransport {

    @Inject
    Brokers brokers;

    @Override
    public CompletionStage<?> externalize(Object payload, RoutingTarget target, Map<String, Object> headers) {
        brokers.send("preferred", payload);
        return CompletableFuture.completedFuture("preferred-ack");
    }
}
