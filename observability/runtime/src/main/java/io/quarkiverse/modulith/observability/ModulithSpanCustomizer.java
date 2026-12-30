package io.quarkiverse.modulith.observability;

import io.opentelemetry.api.trace.SpanBuilder;

/**
 * Customizes the spans of module invocations with the OpenTelemetry API, a Quarkus addition to
 * {@link ModulithObservationConvention}, which names and tags spans and timers alike. Implementations are CDI beans;
 * the span already carries the name and attributes of the convention when they are called.
 */
public interface ModulithSpanCustomizer {

    /**
     * @param invocation the module invocation the span is created for
     * @param span the span, not started yet
     */
    void customize(ModuleInvocation invocation, SpanBuilder span);
}
