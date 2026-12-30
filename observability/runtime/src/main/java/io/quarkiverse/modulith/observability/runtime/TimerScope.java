package io.quarkiverse.modulith.observability.runtime;

import java.util.Optional;

import io.micrometer.core.instrument.LongTaskTimer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;

/**
 * A running timer of a module invocation, tagged with the error, if any, like Micrometer's observation handler does,
 * and the running long task timer of the invocation when the application asked for it.
 */
final class TimerScope implements ObservationScope {

    private final MeterRegistry registry;
    private final String name;
    private final Tags tags;
    private final Timer.Sample sample;
    private final Optional<LongTaskTimer.Sample> active;
    private String error = "none";

    TimerScope(MeterRegistry registry, String name, Tags tags, Timer.Sample sample,
            Optional<LongTaskTimer.Sample> active) {
        this.registry = registry;
        this.name = name;
        this.tags = tags;
        this.sample = sample;
        this.active = active;
    }

    @Override
    public void error(Throwable error) {
        this.error = error.getClass().getSimpleName();
    }

    @Override
    public void stop() {
        active.ifPresent(LongTaskTimer.Sample::stop);
        sample.stop(Timer.builder(name).tags(tags).tag("error", error).register(registry));
    }
}
