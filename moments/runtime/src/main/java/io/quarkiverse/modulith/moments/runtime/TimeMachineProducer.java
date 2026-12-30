package io.quarkiverse.modulith.moments.runtime;

import java.time.Clock;

import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.moments.support.MomentsProperties;
import io.quarkiverse.modulith.moments.support.TimeMachine;
import io.quarkus.arc.DefaultBean;

/**
 * Produces the {@link TimeMachine} bean (also injectable as {@code Moments} and {@code Now}). Registered by the
 * deployment module instead of {@link MomentsProducer} when {@code quarkus.modulith.moments.enable-time-machine=true}.
 */
@Singleton
public class TimeMachineProducer {

    /**
     * A default bean: an application that produces its own {@link MomentsProperties} keeps deciding.
     */
    @Produces
    @Singleton
    @DefaultBean
    MomentsProperties properties(MomentsConfig config) {
        return MomentsBeans.properties(config, true);
    }

    @Produces
    @Singleton
    TimeMachine timeMachine(Instance<Clock> clocks, Event<Object> events, MomentsProperties properties) {
        return new TimeMachine(MomentsBeans.clock(clocks), events, properties);
    }
}
