package io.quarkiverse.modulith.observability.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.TraceFlags;
import io.opentelemetry.api.trace.TraceState;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.quarkiverse.modulith.observability.ModuleInvocation;

class ServerSpansTest {

    static final ModuleInvocation CALL = new ModuleInvocation("order", "Orders", "complete", "event-listener",
            "Orders > c.a.o.Orders.complete()");
    static final String TRACE = "0af7651916cd43dd8448eb211c80319c";
    static final String PARENT = "b7ad6b7169203331";

    final InMemorySpanExporter exporter = InMemorySpanExporter.create();
    final Tracer tracer = SdkTracerProvider.builder().addSpanProcessor(SimpleSpanProcessor.create(exporter)).build()
            .get("test");

    @ParameterizedTest
    @CsvSource({
            "SERVER, none, true",
            "SERVER, remote, true",
            "SERVER, local, false",
            "INTERNAL, none, false",
            "CONSUMER, remote, false" })
    void tagsTheServerSpanThatStartsTheTraceInTheApplication(SpanKind kind, String parent, boolean tagged) {
        // arrange
        Span span = tracer.spanBuilder("GET /orders").setSpanKind(kind).setParent(parent(parent)).startSpan();

        // act
        ServerSpans.tag(span, CALL);
        span.end();

        // assert
        Map<AttributeKey<?>, Object> expected = tagged
                ? Attributes.builder().put("module.identifier", "order").put("module.name", "Orders")
                        .put("module.invocation-type", "event-listener").build().asMap()
                : Map.of();
        assertThat(exporter.getFinishedSpanItems().get(0).getAttributes().asMap()).isEqualTo(expected);
    }

    @Test
    void keepsTheFirstModuleOfTheRequest() {
        // arrange
        Span span = tracer.spanBuilder("GET /orders").setSpanKind(SpanKind.SERVER).setNoParent().startSpan();
        ModuleInvocation second = new ModuleInvocation("inventory", "Inventory", "reserve", "bean", "reserve");

        // act
        ServerSpans.tag(span, CALL);
        ServerSpans.tag(span, second);
        span.end();

        // assert
        assertThat(exporter.getFinishedSpanItems().get(0).getAttributes().get(AttributeKey.stringKey(
                "module.identifier"))).isEqualTo("order");
        assertThat(exporter.getFinishedSpanItems().get(0).getAttributes().get(AttributeKey.stringKey("module.name")))
                .isEqualTo("Orders");
    }

    @Test
    void leavesASpanThatIsNotRecordingAlone() {
        // arrange
        Span span = Span.getInvalid();

        // act
        ServerSpans.tag(span, CALL);

        // assert
        assertThat(span.isRecording()).isFalse();
        assertThat(exporter.getFinishedSpanItems()).isEmpty();
    }

    Context parent(String kind) {
        return switch (kind) {
            case "remote" -> Context.root().with(Span.wrap(SpanContext.createFromRemoteParent(TRACE, PARENT,
                    TraceFlags.getSampled(), TraceState.getDefault())));
            case "local" -> Context.root().with(tracer.spanBuilder("filter").setNoParent().startSpan());
            default -> Context.root();
        };
    }
}
