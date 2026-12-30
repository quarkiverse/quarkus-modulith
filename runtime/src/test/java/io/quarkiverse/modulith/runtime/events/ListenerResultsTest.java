package io.quarkiverse.modulith.runtime.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.smallrye.mutiny.Uni;

class ListenerResultsTest {

    static final IllegalStateException FAILURE = new IllegalStateException("late failure");

    @AfterEach
    void clearInterrupt() {
        Thread.interrupted();
    }

    static Stream<Object> plainResults() {
        return Stream.of(null, "a value", Optional.of("a value"));
    }

    @ParameterizedTest
    @MethodSource("plainResults")
    void resultsThatAreNoPromiseAreDoneAtOnce(Object result) {
        // act
        Optional<CompletableFuture<Object>> future = ListenerResults.future(result);

        // assert
        assertThat(future).isEmpty();
    }

    @Test
    void mirrorsACompletionStageWithoutTouchingIt() {
        // arrange
        CompletableFuture<String> source = new CompletableFuture<>();

        // act
        CompletableFuture<Object> future = ListenerResults.future(source.minimalCompletionStage()).orElseThrow();
        boolean succeededBefore = ListenerResults.succeeded(future);
        future.cancel(true);
        source.complete("done");

        // assert
        assertThat(succeededBefore).isFalse();
        assertThat(source).isCompletedWithValue("done");
        assertThat(ListenerResults.succeeded(future)).isFalse();
    }

    @Test
    void subscribesToAUniOnce() {
        // arrange
        AtomicInteger subscriptions = new AtomicInteger();
        Uni<String> uni = Uni.createFrom().item(() -> "item " + subscriptions.incrementAndGet());

        // act
        CompletableFuture<Object> future = ListenerResults.future(uni).orElseThrow();

        // assert
        assertThat(ListenerResults.succeeded(future)).isTrue();
        assertThat(future).isCompletedWithValue("item 1");
        assertThat(subscriptions).hasValue(1);
    }

    @Test
    void aFailedResultDidNotSucceed() {
        // act
        CompletableFuture<Object> future = ListenerResults.future(CompletableFuture.failedFuture(FAILURE)).orElseThrow();

        // assert
        assertThat(ListenerResults.succeeded(future)).isFalse();
    }

    @Test
    void awaitReturnsOnceTheResultIsThere() {
        // arrange
        CompletableFuture<String> source = new CompletableFuture<>();
        CompletableFuture<Object> future = ListenerResults.future(source).orElseThrow();
        Thread.ofVirtual().start(() -> source.complete("done"));

        // act
        ListenerResults.await(future);

        // assert
        assertThat(future).isCompletedWithValue("done");
    }

    static Stream<Arguments> failedResults() {
        return Stream.of(
                arguments(CompletableFuture.failedFuture(FAILURE)),
                arguments(CompletableFuture.failedFuture(FAILURE).thenApply(value -> value)),
                arguments(CompletableFuture.failedFuture(new CompletionException(new CompletionException(FAILURE)))),
                arguments(Uni.createFrom().failure(FAILURE)));
    }

    @ParameterizedTest
    @MethodSource("failedResults")
    void awaitThrowsTheFailureOfTheResult(Object result) {
        // arrange
        CompletableFuture<Object> future = ListenerResults.future(result).orElseThrow();

        // act
        Throwable thrown = catchThrowable(() -> ListenerResults.await(future));

        // assert
        assertThat(thrown).isInstanceOf(ListenerFailure.class).hasCause(FAILURE);
    }

    @Test
    void awaitReportsACancelledResult() {
        // arrange
        CompletableFuture<String> source = new CompletableFuture<>();
        source.cancel(false);
        CompletableFuture<Object> future = ListenerResults.future(source).orElseThrow();

        // act
        Throwable thrown = catchThrowable(() -> ListenerResults.await(future));

        // assert
        assertThat(thrown).isInstanceOf(CancellationException.class);
    }

    @Test
    void awaitStopsWhenTheThreadIsInterruptedAndKeepsItInterrupted() {
        // arrange
        CompletableFuture<Object> future = ListenerResults.future(new CompletableFuture<String>()).orElseThrow();
        Thread.currentThread().interrupt();

        // act
        Throwable thrown = catchThrowable(() -> ListenerResults.await(future));

        // assert
        assertThat(thrown).isInstanceOf(ListenerFailure.class).hasCauseInstanceOf(InterruptedException.class);
        assertThat(Thread.currentThread().isInterrupted()).isTrue();
    }

    static Stream<Arguments> wrappedFailures() {
        CompletionException bare = new CompletionException("no cause", null);
        return Stream.of(
                arguments(FAILURE, FAILURE),
                arguments(new CompletionException(FAILURE), FAILURE),
                arguments(new CompletionException(new CompletionException(FAILURE)), FAILURE),
                arguments(bare, bare),
                arguments(new CompletionException(bare), bare));
    }

    @ParameterizedTest
    @MethodSource("wrappedFailures")
    void unwrapsTheCompletionExceptionsOfDependentStages(Throwable failure, Throwable expected) {
        // act
        Throwable unwrapped = ListenerResults.unwrap(failure);

        // assert
        assertThat(unwrapped).isSameAs(expected);
    }
}
