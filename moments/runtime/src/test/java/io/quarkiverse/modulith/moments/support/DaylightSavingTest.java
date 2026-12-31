package io.quarkiverse.modulith.moments.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.quarkiverse.modulith.moments.HourHasPassed;

class DaylightSavingTest {

    private static final MomentsProperties BERLIN = MomentsProperties.defaults()
            .withZoneId(ZoneId.of("Europe/Berlin")).withLocale(Locale.GERMANY);

    private final List<Object> events = new CopyOnWriteArrayList<>();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2026-03-29T01:00:00Z|2026-03-29T02:00",
            "2026-03-29T02:00:00Z|2026-03-29T03:00",
            "2026-10-25T00:00:00Z|2026-10-25T01:00",
            "2026-10-25T01:00:00Z|2026-10-25T01:00",
            "2026-10-25T02:00:00Z|2026-10-25T02:00"
    })
    void hourlyJobsPublishTheLocalHourBeforeNow(Instant tick, LocalDateTime published) {
        // arrange
        Moments moments = new Moments(new MutableClock(tick), events::add, BERLIN);

        // act
        moments.everyHour();

        // assert
        assertThat(events).containsExactly(HourHasPassed.of(published));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2026-03-29T00:30:00Z|2026-03-29T01:00,2026-03-29T02:00,2026-03-29T03:00",
            "2026-10-25T00:30:00Z|2026-10-25T02:00"
    })
    void timeMachineCountsLocalHoursAcrossTheTransition(Instant start, String published) {
        // arrange
        TimeMachine timeMachine = new TimeMachine(new MutableClock(start), events::add, BERLIN);

        // act
        timeMachine.shiftBy(Duration.ofHours(2));

        // assert
        assertThat(events).containsExactlyElementsOf(List.of(published.split(",")).stream()
                .map(LocalDateTime::parse).map(HourHasPassed::of).toList());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "2026-03-29T00:30:00Z|HourHasPassed[2026-03-29T01:00] at 2026-03-29T03:00,HourHasPassed[2026-03-29T02:00] at 2026-03-29T03:00,HourHasPassed[2026-03-29T03:00] at 2026-03-29T04:00|2026-03-29T04:30",
            "2026-10-25T00:30:00Z|HourHasPassed[2026-10-25T02:00] at 2026-10-25T03:00|2026-10-25T03:30"
    })
    void timeMachineClockIsAtEachHourAcrossTheTransition(Instant start, String seen, LocalDateTime end) {
        // arrange
        List<String> observed = new ArrayList<>();
        AtomicReference<TimeMachine> reference = new AtomicReference<>();
        TimeMachine timeMachine = new TimeMachine(new MutableClock(start),
                event -> observed.add(event + " at " + reference.get().now()), BERLIN);
        reference.set(timeMachine);

        // act
        timeMachine.shiftBy(Duration.ofHours(2));

        // assert
        assertThat(observed).containsExactly(seen.split(","));
        assertThat(timeMachine.now()).isEqualTo(end);
    }

    @Test
    void timeMachineClockStaysAtTheSkippedMinutesOfASpringTransition() {
        // arrange
        List<String> events = new ArrayList<>();
        List<Instant> instants = new ArrayList<>();
        AtomicReference<TimeMachine> reference = new AtomicReference<>();
        TimeMachine timeMachine = new TimeMachine(new MutableClock(Instant.parse("2026-03-29T00:59:00Z")), event -> {
            events.add(event.toString());
            instants.add(reference.get().instant());
        }, BERLIN.withGranularity(Granularity.MINUTES));
        reference.set(timeMachine);

        // act
        timeMachine.shiftBy(Duration.ofMinutes(2));

        // assert
        assertThat(events).hasSize(64).startsWith("MinuteHasPassed[2026-03-29T01:59]", "HourHasPassed[2026-03-29T01:00]",
                "MinuteHasPassed[2026-03-29T02:00]").endsWith("MinuteHasPassed[2026-03-29T03:00]");
        assertThat(instants).isSorted().startsWith(Instant.parse("2026-03-29T01:00:00Z"))
                .endsWith(Instant.parse("2026-03-29T01:01:00Z"))
                .allSatisfy(it -> assertThat(it).isBetween(Instant.parse("2026-03-29T01:00:00Z"),
                        Instant.parse("2026-03-29T01:01:00Z")));
        assertThat(timeMachine.instant()).isEqualTo(Instant.parse("2026-03-29T01:01:00Z"));
    }

    @Test
    void timeMachineClockStaysOnTheSecondPassOfAnAutumnTransition() {
        // arrange
        List<String> seen = new ArrayList<>();
        AtomicReference<TimeMachine> reference = new AtomicReference<>();
        TimeMachine timeMachine = new TimeMachine(new MutableClock(Instant.parse("2026-10-25T01:10:00Z")),
                event -> seen.add(event + " at " + reference.get().instant()), BERLIN.withGranularity(Granularity.MINUTES));
        reference.set(timeMachine);

        // act
        timeMachine.shiftBy(Duration.ofMinutes(2));

        // assert
        assertThat(seen).containsExactly(
                "MinuteHasPassed[2026-10-25T02:10] at 2026-10-25T01:11:00Z",
                "MinuteHasPassed[2026-10-25T02:11] at 2026-10-25T01:12:00Z");
        assertThat(timeMachine.instant()).isEqualTo(Instant.parse("2026-10-25T01:12:00Z"));
    }
}
