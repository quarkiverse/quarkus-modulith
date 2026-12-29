package io.quarkiverse.modulith.it.moments.clock;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import io.quarkiverse.modulith.moments.DayHasPassed;
import io.quarkiverse.modulith.moments.support.Now;

/**
 * The time {@link Now} returns while each {@link DayHasPassed} is published. A plain observer, so it runs on the
 * thread that shifts the time, while the time machine is at the moment the event is due.
 */
@ApplicationScoped
public class ObservedTimes {

    private final List<String> observed = new CopyOnWriteArrayList<>();

    @Inject
    Now now;

    void on(@Observes DayHasPassed event) {
        observed.add(event + " at " + now.now());
    }

    List<String> observed() {
        return List.copyOf(observed);
    }

    void clear() {
        observed.clear();
    }
}
