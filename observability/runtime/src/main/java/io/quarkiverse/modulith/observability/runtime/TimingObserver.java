package io.quarkiverse.modulith.observability.runtime;

import java.util.Optional;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.micrometer.core.instrument.LongTaskTimer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;
import io.quarkiverse.modulith.observability.ModuleInvocation;
import io.quarkiverse.modulith.observability.ModulithObservationConvention;

/**
 * Times module invocations with the timer Spring Modulith's observation records, {@code module.invocations} unless the
 * {@link ModulithObservationConvention} names it differently, and on request counts the running invocations with the
 * long task timer of the same name plus {@value #ACTIVE}, as Micrometer's observation handler does.
 */
@Singleton
public class TimingObserver implements InvocationObserver {

    static final String ACTIVE = ".active";

    @Inject
    MeterRegistry registry;

    @Inject
    ModulithObservationConvention convention;

    @Inject
    InvocationMetricsConfig config;

    @Override
    public ObservationScope start(ModuleInvocation invocation) {
        ObservedInvocation observed = ObservedInvocation.of(convention, invocation);
        Tags tags = Tags.of(observed.lowCardinality().entrySet().stream()
                .map(it -> Tag.of(it.getKey(), it.getValue())).toList());
        Optional<LongTaskTimer.Sample> active = config.includeActiveLongTaskTimer()
                ? Optional.of(LongTaskTimer.builder(observed.name() + ACTIVE).tags(tags).register(registry).start())
                : Optional.empty();
        return new TimerScope(registry, observed.name(), tags, Timer.start(registry), active);
    }
}
