package io.quarkiverse.modulith.events.jpa.deployment.futures;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

import io.quarkiverse.modulith.ApplicationModuleListener;
import io.quarkiverse.modulith.events.jpa.deployment.fixtures.order.OrderPlaced;
import io.smallrye.mutiny.Uni;

/**
 * Listeners whose work is done when the result they return completes. The test completes the pending results.
 */
public class FutureListeners {

    public static final CompletableFuture<String> ASYNC = new CompletableFuture<>();
    public static final CompletableFuture<String> SYNC = new CompletableFuture<>();
    public static final CountDownLatch RETURNED = new CountDownLatch(2);
    public static final List<String> SUBSCRIBED = new CopyOnWriteArrayList<>();

    @ApplicationModuleListener(id = "future-async")
    CompletableFuture<String> waitingInItsTransaction(OrderPlaced event) {
        RETURNED.countDown();
        return ASYNC;
    }

    @ApplicationModuleListener(id = "future-sync", async = false)
    CompletionStage<String> completedLater(OrderPlaced event) {
        RETURNED.countDown();
        return SYNC;
    }

    @ApplicationModuleListener(id = "future-failing")
    CompletableFuture<Void> failing(OrderPlaced event) {
        return CompletableFuture.failedFuture(new IllegalStateException("declined " + event.orderId()));
    }

    @ApplicationModuleListener(id = "uni")
    Uni<String> lazy(OrderPlaced event) {
        return Uni.createFrom().item(event::orderId).invoke(SUBSCRIBED::add);
    }
}
