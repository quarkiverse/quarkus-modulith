package io.quarkiverse.modulith.events.externalization.runtime;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

/**
 * Sends every externalized event through several transports, like Spring Modulith, where every broker module on the
 * class path externalizes the event. The build registers it only when CDI would not know which transport to inject,
 * for example with {@code quarkus-modulith-events-messaging} and {@code quarkus-modulith-events-jms} together. An
 * application with one transport never sees it.
 * <p>
 * The event counts as sent once every transport acknowledged it. When one fails, the send fails after the others
 * completed, and the event is sent again through every transport when its publication is resubmitted, so a transport
 * that acknowledged gets the event twice: delivery is at least once per transport.
 */
public class FanOutTransport implements EventExternalizationTransport {

    private final List<EventExternalizationTransport> transports;

    /**
     * @param transports the transports, in the order events are handed to them
     */
    public FanOutTransport(List<EventExternalizationTransport> transports) {
        this.transports = List.copyOf(transports);
    }

    /**
     * @return the transports, in the order events are handed to them
     */
    public List<EventExternalizationTransport> transports() {
        return transports;
    }

    /**
     * @return completes with the results of the transports, in their order, once all of them acknowledged
     */
    @Override
    public CompletionStage<?> externalize(Object payload, RoutingTarget target, Map<String, Object> headers) {
        return all(transports.stream().map(transport -> send(transport, payload, target, headers)).toList());
    }

    private static CompletableFuture<Object> send(EventExternalizationTransport transport, Object payload,
            RoutingTarget target, Map<String, Object> headers) {
        CompletionStage<?> sent;
        try {
            sent = transport.externalize(payload, target, headers);
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
        if (Objects.isNull(sent)) {
            return CompletableFuture.failedFuture(nullStage(transport));
        }
        return sent.toCompletableFuture().thenApply(result -> result);
    }

    /**
     * @return the failure of a transport that returned no stage
     */
    public static IllegalStateException nullStage(EventExternalizationTransport transport) {
        return new IllegalStateException(
                "The externalization transport " + transport.getClass().getName() + " returned null");
    }

    /**
     * Waits for every send, so that none is still running when the outcome is recorded.
     *
     * @return completes with the results of the sends, in their order, once all of them completed, and fails with the
     *         failure of the first failed send in that order, which carries the failures of the others as suppressed
     *         (they are added to that exception itself, so a transport should not fail with a shared instance)
     */
    public static <T> CompletableFuture<List<T>> all(List<CompletableFuture<T>> sends) {
        return CompletableFuture.allOf(sends.toArray(CompletableFuture[]::new))
                .handle((done, failure) -> sends.stream().map(FanOutTransport::failureOf).flatMap(Optional::stream)
                        .toList())
                .thenCompose(failures -> failures.isEmpty()
                        ? CompletableFuture.completedFuture(sends.stream().map(CompletableFuture::join).toList())
                        : CompletableFuture.failedFuture(withSuppressed(failures)));
    }

    private static Optional<Throwable> failureOf(CompletableFuture<?> completed) {
        return Optional.ofNullable(completed.handle((result, failure) -> failure).join())
                .map(failure -> failure instanceof CompletionException
                        ? Optional.ofNullable(failure.getCause()).orElse(failure)
                        : failure);
    }

    private static Throwable withSuppressed(List<Throwable> failures) {
        Throwable first = failures.get(0);
        failures.stream().skip(1).filter(other -> other != first).forEach(first::addSuppressed);
        return first;
    }
}
