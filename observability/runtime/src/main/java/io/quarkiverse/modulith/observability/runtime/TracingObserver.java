package io.quarkiverse.modulith.observability.runtime;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanBuilder;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.quarkiverse.modulith.observability.ModuleInvocation;
import io.quarkiverse.modulith.observability.ModulithObservationConvention;
import io.quarkiverse.modulith.observability.ModulithSpanCustomizer;
import io.quarkus.arc.All;

/**
 * Opens an OpenTelemetry span per module invocation, named and tagged as the {@link ModulithObservationConvention}
 * says, by default like Spring Modulith's observation. A module entered directly from the server span of a request
 * also tags that span, see {@link ServerSpans}.
 */
@Singleton
public class TracingObserver implements InvocationObserver {

    @Inject
    Tracer tracer;

    @Inject
    ModulithObservationConvention convention;

    @Inject
    @All
    List<ModulithSpanCustomizer> customizers;

    @Override
    public ObservationScope start(ModuleInvocation invocation) {
        ServerSpans.tag(Span.current(), invocation);
        ObservedInvocation observed = ObservedInvocation.of(convention, invocation);
        SpanBuilder builder = tracer.spanBuilder(observed.contextualName()).setParent(Context.current());
        observed.lowCardinality().forEach(builder::setAttribute);
        observed.highCardinality().forEach(builder::setAttribute);
        customizers.forEach(it -> it.customize(invocation, builder));
        Span span = builder.startSpan();
        Scope scope = Context.current().with(span).with(ModuleContextKey.KEY, invocation.moduleIdentifier())
                .makeCurrent();
        return new SpanScope(span, scope);
    }
}
