package io.quarkiverse.modulith.moments.deployment.fixtures;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.jmolecules.event.types.DomainEvent;

import io.quarkiverse.modulith.moments.support.Now;

/**
 * Records the time {@link Now} returns while each moment event is fired.
 */
@Singleton
public class RecordedTimes {

    private final List<LocalDateTime> times = new CopyOnWriteArrayList<>();

    @Inject
    Now now;

    void on(@Observes DomainEvent event) {
        times.add(now.now());
    }

    public List<LocalDateTime> times() {
        return List.copyOf(times);
    }
}
