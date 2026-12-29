package io.quarkiverse.modulith.observability.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.micrometer.core.instrument.LongTaskTimer;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.quarkiverse.modulith.observability.ModuleInvocation;
import io.quarkiverse.modulith.observability.ModulithObservationConvention;

/**
 * The tracing and the timing observer with the default and with a custom {@link ModulithObservationConvention}.
 */
class ObserversTest {

    static final ModuleInvocation CALL = new ModuleInvocation("order", "Orders", "complete", "bean",
            "Orders > c.a.o.Orders.complete()");
    static final ModulithObservationConvention CUSTOM = new TestConvention("calls", "complete an order",
            Map.of("module", "order"), Map.of("method", "complete"));

    final InMemorySpanExporter exporter = InMemorySpanExporter.create();
    final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    @Test
    void namesAndTagsTheSpanLikeSpringModulithByDefault() {
        // arrange
        TracingObserver observer = tracing(new DefaultModulithObservationConvention());

        // act
        observer.start(CALL).stop();

        // assert
        SpanData span = exporter.getFinishedSpanItems().get(0);
        assertThat(span.getName()).isEqualTo("Orders > c.a.o.Orders.complete()");
        assertThat(span.getAttributes().asMap()).isEqualTo(Attributes.builder().put("module.identifier", "order")
                .put("module.name", "Orders").put("module.invocation-type", "bean").put("module.method", "complete")
                .build().asMap());
    }

    @Test
    void namesAndTagsTheSpanAsTheConventionSaysBeforeTheCustomizersRun() {
        // arrange
        TracingObserver observer = tracing(CUSTOM);
        observer.customizers = List.of((invocation, span) -> span.setAttribute("method", "customized"));

        // act
        observer.start(CALL).stop();

        // assert
        SpanData span = exporter.getFinishedSpanItems().get(0);
        assertThat(span.getName()).isEqualTo("complete an order");
        assertThat(span.getAttributes().asMap()).isEqualTo(Attributes.builder().put("module", "order")
                .put("method", "customized").build().asMap());
    }

    @Test
    void opensNoSpanForAConventionThatReturnsNull() {
        // arrange
        TracingObserver observer = tracing(new TestConvention("calls", null, Map.of(), Map.of()));

        // act
        Throwable thrown = catchThrowable(() -> observer.start(CALL));

        // assert
        assertThat(thrown).isInstanceOf(IllegalStateException.class)
                .hasMessage(TestConvention.class.getName() + ".getContextualName returned null");
        assertThat(exporter.getFinishedSpanItems()).isEmpty();
    }

    @Test
    void timesWithTheNameAndTagsOfSpringModulithByDefault() {
        // arrange
        TimingObserver observer = timing(new DefaultModulithObservationConvention(), false);

        // act
        observer.start(CALL).stop();

        // assert
        Timer timer = registry.get("module.invocations").tags("module.identifier", "order", "module.name", "Orders",
                "module.invocation-type", "bean", "error", "none").timer();
        assertThat(timer.count()).isEqualTo(1);
        assertThat(registry.getMeters()).hasSize(1);
    }

    @Test
    void timesWithTheNameAndTagsOfTheConvention() {
        // arrange
        TimingObserver observer = timing(CUSTOM, false);
        ObservationScope scope = observer.start(CALL);

        // act
        scope.error(new IllegalStateException("broken"));
        scope.stop();

        // assert
        assertThat(registry.get("calls").tags("module", "order", "error", "IllegalStateException").timer().count())
                .isEqualTo(1);
        assertThat(registry.getMeters()).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(strings = { "default", "custom" })
    void countsTheRunningInvocationsOnRequest(String kind) {
        // arrange
        boolean custom = kind.equals("custom");
        TimingObserver observer = timing(custom ? CUSTOM : new DefaultModulithObservationConvention(), true);
        String name = custom ? "calls.active" : "module.invocations.active";

        // act
        ObservationScope scope = observer.start(CALL);
        int running = registry.get(name).longTaskTimer().activeTasks();
        scope.stop();

        // assert
        LongTaskTimer active = registry.get(name).longTaskTimer();
        assertThat(running).isEqualTo(1);
        assertThat(active.activeTasks()).isZero();
        assertThat(active.getId().getTags()).extracting(it -> it.getKey())
                .isEqualTo(custom ? List.of("module")
                        : List.of("module.identifier", "module.invocation-type",
                                "module.name"));
        assertThat(registry.getMeters()).hasSize(2);
    }

    TracingObserver tracing(ModulithObservationConvention convention) {
        TracingObserver observer = new TracingObserver();
        observer.tracer = SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(exporter)).build()
                .get("test");
        observer.convention = convention;
        observer.customizers = List.of();
        return observer;
    }

    TimingObserver timing(ModulithObservationConvention convention, boolean active) {
        TimingObserver observer = new TimingObserver();
        observer.registry = registry;
        observer.convention = convention;
        observer.config = () -> active;
        return observer;
    }
}
