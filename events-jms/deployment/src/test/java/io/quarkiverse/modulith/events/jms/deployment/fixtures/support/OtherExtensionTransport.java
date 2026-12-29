package io.quarkiverse.modulith.events.jms.deployment.fixtures.support;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import jakarta.annotation.Priority;
import jakarta.enterprise.inject.Reserve;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

/**
 * Declared like the transport of another transport extension: a reserve bean of priority 0.
 */
@Singleton
@Reserve
@Priority(0)
public class OtherExtensionTransport implements EventExternalizationTransport {

    @Override
    public CompletionStage<?> externalize(Object payload, RoutingTarget target, Map<String, Object> headers) {
        return CompletableFuture.completedFuture("other");
    }
}
