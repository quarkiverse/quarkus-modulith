package io.quarkiverse.modulith.runtime.events;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;

import io.smallrye.mutiny.Uni;

/**
 * The results of listener methods that finish their work later: a {@link CompletionStage} or a Mutiny {@link Uni}.
 */
final class ListenerResults {

    private ListenerResults() {
    }

    /**
     * @param result what the listener method returned, {@code null} for a {@code void} method
     * @return a future that completes like the result, empty when the listener was done when it returned. A
     *         {@link Uni} is subscribed to, which is what starts its work.
     */
    static Optional<CompletableFuture<Object>> future(Object result) {
        if (result instanceof Uni<?> uni) {
            return Optional.of(mirror(uni.subscribeAsCompletionStage()));
        }
        if (result instanceof CompletionStage<?> stage) {
            return Optional.of(mirror(stage));
        }
        return Optional.empty();
    }

    /**
     * A {@link CompletionStage} need not support {@link CompletionStage#toCompletableFuture()}, and cancelling or
     * completing the future the listener returned is not for the dispatcher to do, so the result is mirrored.
     */
    private static CompletableFuture<Object> mirror(CompletionStage<?> stage) {
        CompletableFuture<Object> future = new CompletableFuture<>();
        stage.whenComplete((value, failure) -> {
            if (Objects.isNull(failure)) {
                future.complete(value);
            } else {
                future.completeExceptionally(failure);
            }
        });
        return future;
    }

    /**
     * @return whether the result is there and is not a failure
     */
    static boolean succeeded(CompletableFuture<Object> future) {
        return future.isDone() && !future.isCompletedExceptionally();
    }

    /**
     * Waits for the result on the calling thread.
     *
     * @throws ListenerFailure with the failure of the result, or with the {@link InterruptedException} when the thread
     *         was interrupted, which leaves it interrupted
     */
    static void await(CompletableFuture<Object> future) {
        try {
            future.get();
        } catch (ExecutionException e) {
            throw new ListenerFailure(unwrap(e.getCause()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ListenerFailure(e);
        }
    }

    /**
     * @return the failure of the listener's work, without the {@link CompletionException}s dependent stages wrap it in
     */
    static Throwable unwrap(Throwable failure) {
        Throwable current = failure;
        while (current instanceof CompletionException && Objects.nonNull(current.getCause())) {
            current = current.getCause();
        }
        return current;
    }
}
