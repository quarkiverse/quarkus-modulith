package io.quarkiverse.modulith.moments.runtime;

import java.time.Clock;

import jakarta.enterprise.event.Event;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.moments.support.Moments;
import io.quarkiverse.modulith.moments.support.MomentsProperties;
import io.quarkus.arc.DefaultBean;

/**
 * Produces the {@link Moments} bean (also injectable as {@code Now}). Registered by the deployment module when moments
 * are enabled and the time machine is not.
 */
@Singleton
public class MomentsProducer {

    /**
     * A default bean: an application that produces its own {@link MomentsProperties} keeps deciding.
     */
    @Produces
    @Singleton
    @DefaultBean
    MomentsProperties properties(MomentsConfig config) {
        return MomentsBeans.properties(config, false);
    }

    @Produces
    @Singleton
    Moments moments(Instance<Clock> clocks, Event<Object> events, MomentsProperties properties) {
        return new Moments(MomentsBeans.clock(clocks), events, properties);
    }
}
