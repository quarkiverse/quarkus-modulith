package io.quarkiverse.modulith.runtime.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.stream.Stream;

import jakarta.transaction.Transactional.TxType;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.smallrye.mutiny.Uni;

/**
 * Listeners that return a {@link java.util.concurrent.CompletionStage} or a {@link Uni}: the publication is completed
 * when the result is there and failed when the result fails, like Spring Modulith does for a {@code CompletableFuture}.
 */
class ListenerResultCompletionTest {

    static final OrderShipped EVENT = new OrderShipped("o-1");

    final List<String> contextCalls = new ArrayList<>();
    final List<String> work = new CopyOnWriteArrayList<>();
    final FakeTransactions transactions = new FakeTransactions();
    final FakeRegistry registry = new FakeRegistry();
    final FakeExecutor executor = new FakeExecutor();

    @AfterEach
    void clearInterrupt() {
        Thread.interrupted();
    }

    static Stream<Arguments> resultsThatAreThere() {
        Supplier<Object> future = () -> CompletableFuture.completedFuture("done");
        Supplier<Object> stage = () -> CompletableFuture.completedFuture("done").minimalCompletionStage();
        Supplier<Object> uni = () -> Uni.createFrom().item("done");
        return Stream.of(true, false).flatMap(async -> Stream.of(arguments(async, future), arguments(async, stage),
                arguments(async, uni)));
    }

    @ParameterizedTest
    @MethodSource("resultsThatAreThere")
    void completesInTheListenerTransactionWhenTheResultIsThere(boolean async, Supplier<Object> result) {
        // arrange
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, async, result);
        transactions.activeInListener = true;

        // act
        dispatch(dispatcher);
        executor.runAll();

        // assert
        assertThat(registry.calls).containsExactly("store l", "processing 1", "completed 1");
        assertThat(transactions.calls).containsExactly("new", "REQUIRES_NEW");
        assertThat(executor.queued).isEmpty();
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({ "IN_LISTENER, false", "IN_INTERCEPTOR, true" })
    void completesAfterTheListenerWhenTheResultIsThereAndNoTransactionCompletes(CompletionTiming timing,
            boolean activeInListener) {
        // arrange
        TestDispatcher dispatcher = dispatcher(timing, true, () -> CompletableFuture.completedFuture("done"));
        transactions.activeInListener = activeInListener;

        // act
        dispatch(dispatcher);
        executor.runAll();

        // assert
        assertThat(registry.calls).containsExactly("store l", "processing 1", "completed 1");
        assertThat(transactions.calls).containsExactly("new", "REQUIRES_NEW", "new");
        assertThat(executor.queued).isEmpty();
    }

    @Test
    void startsTheWorkOfAUni() {
        // arrange
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, false,
                () -> Uni.createFrom().item(() -> work.add("subscribed")));
        transactions.activeInListener = true;

        // act
        dispatch(dispatcher);

        // assert
        assertThat(work).containsExactly("subscribed");
        assertThat(registry.calls).containsExactly("store l", "processing 1", "completed 1");
    }

    @Test
    void asynchronousListenerWaitsForItsResultInsideItsTransaction() {
        // arrange
        Supplier<Object> result = () -> {
            CompletableFuture<String> future = new CompletableFuture<>();
            Thread.ofVirtual().start(() -> {
                registry.calls.add("result");
                future.complete("done");
            });
            return future;
        };
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, true, result);
        transactions.activeInListener = true;

        // act
        dispatch(dispatcher);
        executor.runAll();

        // assert
        assertThat(registry.calls).containsExactly("store l", "processing 1", "result", "completed 1");
        assertThat(transactions.calls).containsExactly("new", "REQUIRES_NEW");
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    static Stream<Supplier<Object>> failedResults() {
        IllegalStateException failure = new IllegalStateException("late failure");
        return Stream.of(
                () -> CompletableFuture.failedFuture(failure),
                () -> CompletableFuture.failedFuture(failure).thenApply(value -> value),
                () -> Uni.createFrom().failure(failure));
    }

    @ParameterizedTest
    @MethodSource("failedResults")
    void asynchronousListenerFailsInItsTransactionWhenItsResultFails(Supplier<Object> result) {
        // arrange
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, true, result);
        transactions.activeInListener = true;

        // act
        dispatch(dispatcher);
        executor.runAll();

        // assert
        assertThat(registry.calls).containsExactly("store l", "processing 1", "failed 1 late failure");
        assertThat(transactions.calls).containsExactly("new", "REQUIRES_NEW", "new");
        assertThat(executor.queued).isEmpty();
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    @Test
    void asynchronousListenerFailsWhenItsThreadIsInterruptedWhileWaiting() {
        // arrange
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, true, CompletableFuture::new);
        transactions.activeInListener = true;
        dispatch(dispatcher);
        Thread.currentThread().interrupt();

        // act
        executor.runAll();

        // assert
        assertThat(registry.calls).containsExactly("store l", "processing 1", "failed 1 null");
        assertThat(Thread.currentThread().isInterrupted()).isTrue();
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    @Test
    void asynchronousListenerFailsWhenItsResultIsCancelled() {
        // arrange
        CompletableFuture<String> cancelled = new CompletableFuture<>();
        cancelled.cancel(false);
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, true, () -> cancelled);
        transactions.activeInListener = true;

        // act
        dispatch(dispatcher);
        executor.runAll();

        // assert
        assertThat(registry.calls).hasSize(3).startsWith("store l", "processing 1").last().asString()
                .startsWith("failed 1 ");
    }

    @ParameterizedTest
    @CsvSource({ "IN_LISTENER, false, true", "IN_INTERCEPTOR, true, true", "IN_LISTENER, true, false",
            "IN_INTERCEPTOR, false, false" })
    void completesOnceAPendingResultIsThereWithoutWaitingOnAThread(CompletionTiming timing, boolean async,
            boolean activeInListener) {
        // arrange
        CompletableFuture<String> result = new CompletableFuture<>();
        TestDispatcher dispatcher = dispatcher(timing, async, () -> result);
        transactions.activeInListener = activeInListener;

        // act
        dispatch(dispatcher);
        executor.runAll();
        List<String> whilePending = List.copyOf(registry.calls);
        boolean idleWhilePending = dispatcher.awaitIdle(Duration.ZERO);
        List<String> contextWhilePending = List.copyOf(contextCalls);
        result.complete("done");
        List<String> beforeTheExecutorRuns = List.copyOf(registry.calls);
        executor.runAll();

        // assert
        assertThat(whilePending).containsExactly("store l", "processing 1");
        assertThat(idleWhilePending).isFalse();
        assertThat(contextWhilePending).containsExactly("activate", "terminate");
        assertThat(beforeTheExecutorRuns).containsExactly("store l", "processing 1");
        assertThat(registry.calls).containsExactly("store l", "processing 1", "completed 1");
        assertThat(transactions.calls).containsExactly("new", "REQUIRES_NEW", "new");
        assertThat(contextCalls).containsExactly("activate", "terminate", "activate", "terminate");
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void failsOnceAPendingResultFails(boolean wrapped) {
        // arrange
        CompletableFuture<String> result = new CompletableFuture<>();
        IllegalStateException failure = new IllegalStateException("late failure");
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, false, () -> result);
        dispatcher.contextActive = true;
        transactions.activeInListener = true;

        // act
        dispatch(dispatcher);
        result.completeExceptionally(wrapped ? new CompletionException(failure) : failure);
        executor.runAll();

        // assert
        assertThat(registry.calls).containsExactly("store l", "processing 1", "failed 1 late failure");
        assertThat(contextCalls).containsExactly("already-active", "already-active");
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    @Test
    void failsASynchronousListenerWhoseResultHasFailedAlreadyWithoutFailingItsTransaction() {
        // arrange
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, false,
                () -> CompletableFuture.failedFuture(new IllegalStateException("failed before")));
        transactions.activeInListener = true;

        // act
        dispatch(dispatcher);
        List<String> beforeTheExecutorRuns = List.copyOf(registry.calls);
        executor.runAll();

        // assert
        assertThat(beforeTheExecutorRuns).containsExactly("store l", "processing 1");
        assertThat(registry.calls).containsExactly("store l", "processing 1", "failed 1 failed before");
    }

    @Test
    void leavesThePublicationIncompleteWhenTheExecutorRejectsTheCompletion() {
        // arrange
        CompletableFuture<String> result = new CompletableFuture<>();
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, false, () -> result);
        transactions.activeInListener = true;
        dispatch(dispatcher);
        executor.reject = true;

        // act
        result.complete("done");

        // assert
        assertThat(registry.calls).containsExactly("store l", "processing 1");
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    /**
     * Without a publication nothing is completed in the transaction of the listener, so an asynchronous listener
     * does not wait for its result in it either.
     */
    @ParameterizedTest
    @CsvSource({ "true, false", "false, false", "true, true", "false, true" })
    void tracksAPendingResultWithoutRegistryAndWithoutWaiting(boolean fails, boolean asyncInTransaction) {
        // arrange
        CompletableFuture<String> result = new CompletableFuture<>();
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, asyncInTransaction, () -> result);
        dispatcher.registry = Optional.empty();
        transactions.activeInListener = asyncInTransaction;

        // act
        dispatch(dispatcher);
        executor.runAll();
        boolean idleWhilePending = dispatcher.awaitIdle(Duration.ZERO);
        if (fails) {
            result.completeExceptionally(new IllegalStateException("late failure"));
        } else {
            result.complete("done");
        }
        executor.runAll();

        // assert
        assertThat(idleWhilePending).isFalse();
        assertThat(registry.calls).isEmpty();
        assertThat(transactions.calls).containsExactly("REQUIRES_NEW");
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    /**
     * The result is completed by another thread, and only once the shutdown is parked in its timed wait: a shutdown that
     * did not wait would return with the delivery still in flight.
     */
    @Test
    void theShutdownWaitsForAPendingResult() throws InterruptedException {
        // arrange
        CompletableFuture<String> result = new CompletableFuture<>();
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, false, () -> result);
        dispatcher.config = new FakeListenerConfig(Duration.ofMinutes(5), CompletionTiming.IN_LISTENER);
        transactions.activeInListener = true;
        dispatch(dispatcher);
        boolean idleBeforeTheShutdown = dispatcher.awaitIdle(Duration.ZERO);
        Thread shutdown = Thread.currentThread();
        AtomicBoolean returned = new AtomicBoolean();
        Thread completion = Thread.ofPlatform().start(() -> {
            while (shutdown.getState() != Thread.State.TIMED_WAITING && !returned.get()) {
                Thread.onSpinWait();
            }
            result.complete("done");
            executor.runAll();
        });

        // act
        dispatcher.onShutdown(null);
        boolean idleAfterTheShutdown = dispatcher.awaitIdle(Duration.ZERO);
        returned.set(true);
        completion.join();

        // assert
        assertThat(idleBeforeTheShutdown).isFalse();
        assertThat(idleAfterTheShutdown).isTrue();
        assertThat(registry.calls).containsExactly("store l", "processing 1", "completed 1");
    }

    @Test
    void theShutdownGivesUpOnAPendingResultAfterItsTimeout() {
        // arrange
        CompletableFuture<String> result = new CompletableFuture<>();
        TestDispatcher dispatcher = dispatcher(CompletionTiming.IN_LISTENER, false, () -> result);
        transactions.activeInListener = true;
        dispatch(dispatcher);

        // act
        dispatcher.onShutdown(null);
        boolean idleAfterTheTimeout = dispatcher.awaitIdle(Duration.ZERO);
        result.complete("done");
        executor.runAll();

        // assert
        assertThat(idleAfterTheTimeout).isFalse();
        assertThat(registry.calls).containsExactly("store l", "processing 1", "completed 1");
        assertThat(dispatcher.awaitIdle(Duration.ZERO)).isTrue();
    }

    void dispatch(ModuleEventDispatcher dispatcher) {
        dispatcher.dispatch(new FakeEventContext(EVENT, Set.of()), OrderShipped.class.getName());
    }

    TestDispatcher dispatcher(CompletionTiming timing, boolean async, Supplier<Object> result) {
        TestDispatcher dispatcher = new TestDispatcher(contextCalls);
        ListenerData data = new ListenerData("l", "Listener", "on", OrderShipped.class.getName(), "module", async,
                "Invoker", OrderShipped.class.getName(), "", TxType.REQUIRES_NEW, false);
        dispatcher.table = new ListenerTable(List.of(data));
        dispatcher.invokers = new ListenerInvokerMaps(Map.of("l", new ResultInvoker(result)), Map.of());
        dispatcher.transactions = transactions;
        dispatcher.executor = executor;
        dispatcher.config = new FakeListenerConfig(Duration.ofMillis(10), timing);
        dispatcher.registry = Optional.of(registry);
        dispatcher.bind();
        return dispatcher;
    }
}
