package io.quarkiverse.modulith.observability.runtime;

import java.util.Objects;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.quarkiverse.modulith.observability.ModuleInvocation;
import io.quarkiverse.modulith.observability.ModulithObservations;

/**
 * Tags the server span of a request with the module the request enters first, like Spring Modulith adds the key
 * values of the module to the HTTP server observation: {@code module.identifier}, {@code module.name} and
 * {@code module.invocation-type}, so traces can be searched by module on their root span.
 * <p>
 * Only a module entered directly from the server span tags it, that is while the server span is the current one, and
 * only the first one does. A span that is not recording, for example of a trace that is not sampled, is left alone.
 */
final class ServerSpans {

    private static final AttributeKey<String> MODULE_IDENTIFIER = AttributeKey
            .stringKey(ModulithObservations.MODULE_IDENTIFIER);

    private ServerSpans() {
    }

    /**
     * @param current the current span when the module is entered
     */
    static void tag(Span current, ModuleInvocation invocation) {
        if (current instanceof ReadableSpan span && isRequestRoot(span)
                && Objects.isNull(span.getAttribute(MODULE_IDENTIFIER))) {
            invocation.lowCardinalityKeyValues().forEach(current::setAttribute);
        }
    }

    /**
     * @return whether the span is a server span that starts the trace in this application: without parent, or with a
     *         parent in the calling application
     */
    private static boolean isRequestRoot(ReadableSpan span) {
        SpanContext parent = span.getParentSpanContext();
        return span.getKind() == SpanKind.SERVER && (!parent.isValid() || parent.isRemote());
    }
}
