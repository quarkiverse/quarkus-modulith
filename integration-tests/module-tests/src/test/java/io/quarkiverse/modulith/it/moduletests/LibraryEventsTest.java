package io.quarkiverse.modulith.it.moduletests;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;

import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import io.quarkiverse.modulith.it.fixtures.library.LibraryEvent;
import io.quarkiverse.modulith.moments.DayHasPassed;
import io.quarkiverse.modulith.moments.HourHasPassed;
import io.quarkiverse.modulith.moments.support.TimeMachine;
import io.quarkiverse.modulith.test.EnableScenarios;
import io.quarkiverse.modulith.test.PublishedEvents;
import io.quarkiverse.modulith.test.PublishedEventsExtension;
import io.quarkiverse.modulith.test.Scenario;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;

/**
 * Events of libraries, whose types are outside the application's base package: those of Quarkus Modulith Moments are
 * recorded by default, those of other packages when {@code quarkus.modulith.test.published-events-packages} names
 * them.
 */
@QuarkusTest
@EnableScenarios
@ExtendWith(PublishedEventsExtension.class)
@TestProfile(LibraryEventsTest.Profile.class)
class LibraryEventsTest {

    public static class Profile implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(
                    "quarkus.modulith.moments.enable-time-machine", "true",
                    "quarkus.scheduler.enabled", "false",
                    "quarkus.modulith.test.published-events-packages", LibraryEvent.class.getPackageName());
        }
    }

    @Inject
    TimeMachine timeMachine;

    @Inject
    Event<Object> events;

    @Test
    void awaitsThePassageOfTimeEventsOfMoments(Scenario scenario, PublishedEvents published) {
        // act
        DayHasPassed day = scenario.stimulate(() -> timeMachine.shiftBy(Duration.ofDays(1)))
                .andWaitAtMost(Duration.ofSeconds(5))
                .andWaitForEventOfType(DayHasPassed.class)
                .toArrive();

        // assert
        assertThat(day.getDate()).isNotNull();
        assertThat(published.ofType(DayHasPassed.class)).containsExactly(day);
        assertThat(published.ofType(HourHasPassed.class)).hasSize(24);
    }

    @Test
    void recordsTheEventsOfTheConfiguredPackages(PublishedEvents published) {
        // act
        events.fire(new LibraryEvent("l-1"));

        // assert
        assertThat(published.ofType(LibraryEvent.class)).containsExactly(new LibraryEvent("l-1"));
    }
}
