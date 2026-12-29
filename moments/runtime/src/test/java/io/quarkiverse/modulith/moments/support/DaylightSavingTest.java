package io.quarkiverse.modulith.moments.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.zone.ZoneRulesProvider;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.quarkiverse.modulith.moments.HourHasPassed;

class DaylightSavingTest {

    private static final MomentsProperties BERLIN = MomentsProperties.defaults()
            .withZoneId(ZoneId.of("Europe/Berlin")).withLocale(Locale.GERMANY);

    static {
        ZoneRulesProvider.registerProvider(new FixedTransitionZones());
    }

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

    /**
     * The time machine replays the ticks of the jobs: one per elapsed hour, each publishing the local hour before the
     * time of the tick, which is what {@link Now#now()} returns meanwhile. The unusual transitions come from
     * {@link FixedTransitionZones}, whose rules no time zone database update changes.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Europe/Berlin|HOURS|2026-03-29T00:30:00Z|PT2H|2026-03-29T04:30"
                    + "|HourHasPassed[2026-03-29T02:00] at 2026-03-29T03:00,HourHasPassed[2026-03-29T03:00] at 2026-03-29T04:00",
            "Europe/Berlin|HOURS|2026-10-25T00:30:00Z|PT2H|2026-10-25T03:30"
                    + "|HourHasPassed[2026-10-25T01:00] at 2026-10-25T02:00,HourHasPassed[2026-10-25T02:00] at 2026-10-25T03:00",
            "Europe/Berlin|MINUTES|2026-03-29T00:58:30Z|PT2M|2026-03-29T03:00:30"
                    + "|MinuteHasPassed[2026-03-29T01:58] at 2026-03-29T01:59,MinuteHasPassed[2026-03-29T02:59] at 2026-03-29T03:00"
                    + ",HourHasPassed[2026-03-29T02:00] at 2026-03-29T03:00",
            "Fixture/MidnightGap|DAYS|2026-03-28T20:30:00Z|PT3H|2026-03-29T02:30"
                    + "|DayHasPassed[2026-03-28] at 2026-03-29T01:00",
            "Fixture/MidnightGap|HOURS|2026-03-28T21:30:00Z|PT1H|2026-03-29T01:30"
                    + "|HourHasPassed[2026-03-29T00:00] at 2026-03-29T01:00,DayHasPassed[2026-03-28] at 2026-03-29T01:00",
            "Fixture/HalfHourShift|HOURS|2026-04-04T13:30:00Z|PT3H|2026-04-05T03:00"
                    + "|HourHasPassed[2026-04-05T00:00] at 2026-04-05T01:00,HourHasPassed[2026-04-05T01:00] at 2026-04-05T02:00"
                    + ",HourHasPassed[2026-04-05T02:00] at 2026-04-05T03:00",
            "Fixture/HalfHourShift|HOURS|2026-10-03T14:45:00Z|PT2H|2026-10-04T03:45"
                    + "|HourHasPassed[2026-10-04T02:00] at 2026-10-04T03:00",
            "Fixture/HalfHourShift|HOURS|2026-10-03T15:40:00Z|PT2H|2026-10-04T04:40"
                    + "|HourHasPassed[2026-10-04T02:00] at 2026-10-04T03:00,HourHasPassed[2026-10-04T03:00] at 2026-10-04T04:00",
            "Fixture/QuarterHourOffset|HOURS|2026-04-04T14:00:00Z|PT2H|2026-04-05T04:45"
                    + "|HourHasPassed[2026-04-05T02:00] at 2026-04-05T03:00,HourHasPassed[2026-04-05T03:00] at 2026-04-05T04:00",
            "Europe/Berlin|MINUTES|2026-10-25T01:30:30Z|PT1M|2026-10-25T02:31:30"
                    + "|MinuteHasPassed[2026-10-25T02:30] at 2026-10-25T02:31"
    })
    void timeMachineMovesTheClockToEachTickAcrossTheTransition(ZoneId zone, Granularity granularity, Instant start,
            Duration shift, LocalDateTime end, String published) {
        // arrange
        List<String> seen = new CopyOnWriteArrayList<>();
        AtomicReference<TimeMachine> reference = new AtomicReference<>();
        TimeMachine timeMachine = new TimeMachine(new MutableClock(start),
                event -> seen.add(event + " at " + reference.get().now()),
                BERLIN.withZoneId(zone).withGranularity(granularity));
        reference.set(timeMachine);

        // act
        timeMachine.shiftBy(shift);

        // assert
        assertThat(seen).containsExactlyElementsOf(List.of(published.split(",")));
        assertThat(timeMachine.now()).isEqualTo(end);
    }
}
