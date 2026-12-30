/**
 * OpenTelemetry spans for calls into application modules and Micrometer counters for module events, with the names
 * and tags of Spring Modulith's observability support.
 * <p>
 * Name and tag the spans and timers of module invocations with a
 * {@link io.quarkiverse.modulith.observability.ModulithObservationConvention} bean, add to their spans with
 * {@link io.quarkiverse.modulith.observability.ModulithSpanCustomizer} beans, and customize the event counters with
 * {@link io.quarkiverse.modulith.observability.ModulithEventMetricsCustomizer} beans.
 */
package io.quarkiverse.modulith.observability;
