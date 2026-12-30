package io.quarkiverse.modulith.moments.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.MonthDay;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalField;
import java.time.temporal.WeekFields;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

import jakarta.enterprise.event.Event;

import org.jboss.logging.Logger;

import io.quarkiverse.modulith.moments.DayHasPassed;
import io.quarkiverse.modulith.moments.HourHasPassed;
import io.quarkiverse.modulith.moments.MinuteHasPassed;
import io.quarkiverse.modulith.moments.MonthHasPassed;
import io.quarkiverse.modulith.moments.QuarterHasPassed;
import io.quarkiverse.modulith.moments.SecondHasPassed;
import io.quarkiverse.modulith.moments.ShiftedQuarter;
import io.quarkiverse.modulith.moments.WeekHasPassed;
import io.quarkiverse.modulith.moments.YearHasPassed;

/**
 * Publishes passage of time events through CDI, so that {@code @Observes} methods and
 * {@code @ApplicationModuleListener}s receive them.
 * <p>
 * The extension registers one scheduler job per unit of the configured {@link Granularity}. Each job publishes the
 * event of the period that has just ended: at 14:00, {@link HourHasPassed} for 13:00. At midnight, the daily job
 * publishes {@link DayHasPassed} and, when the day ends a week, month, quarter or year, {@link WeekHasPassed},
 * {@link MonthHasPassed}, {@link QuarterHasPassed} and {@link YearHasPassed}.
 * <p>
 * Each event is published on its own: when an observer of one event throws, the failure is logged with the event and
 * the remaining events of the same tick or shift are still published.
 */
public class Moments implements Now {

    private static final Logger LOG = Logger.getLogger(Moments.class);
    private static final MonthDay DEC_31ST = MonthDay.of(Month.DECEMBER, 31);

    private final Clock clock;
    private final Consumer<Object> events;
    private final MomentsProperties properties;

    private volatile Duration shift = Duration.ZERO;

    /**
     * Creates a new {@link Moments} for the given {@link Clock}, CDI {@link Event} and {@link MomentsProperties}.
     *
     * @param clock must not be {@literal null}
     * @param events must not be {@literal null}
     * @param properties must not be {@literal null}
     */
    public Moments(Clock clock, Event<Object> events, MomentsProperties properties) {
        this(clock, Objects.requireNonNull(events, "Event must not be null!")::fire, properties);
    }

    Moments(Clock clock, Consumer<Object> events, MomentsProperties properties) {
        this.clock = Objects.requireNonNull(clock, "Clock must not be null!");
        this.events = Objects.requireNonNull(events, "Events must not be null!");
        this.properties = Objects.requireNonNull(properties, "MomentsProperties must not be null!");
    }

    /**
     * Publishes the second that has just passed. Called by the scheduler every second.
     */
    void everySecond() {
        if (publishes(Granularity.SECONDS)) {
            publishSecond(now().minusSeconds(1));
        }
    }

    /**
     * Publishes the minute that has just passed. Called by the scheduler every minute.
     */
    void everyMinute() {
        if (publishes(Granularity.MINUTES)) {
            publishMinute(now().minusMinutes(1));
        }
    }

    /**
     * Publishes the hour that has just passed. Called by the scheduler every hour.
     */
    void everyHour() {
        if (publishes(Granularity.HOURS)) {
            publishHour(now().minusHours(1));
        }
    }

    /**
     * Publishes the day that has just passed and the week, month, quarter and year it ends. Called by the scheduler
     * every midnight.
     */
    void everyMidnight() {
        publishDay(today().minusDays(1));
    }

    /**
     * Returns the methods a scheduler has to call to publish the events of the configured {@link Granularity}, bound to
     * this instance: one {@link Task} per unit the granularity includes, the finest first. The built-in jobs of the
     * extension run exactly these. An application that turns them off
     * ({@code quarkus.modulith.moments.jobs.enabled=false}) can hand the tasks to a scheduler of its own.
     *
     * @return never {@literal null}, unmodifiable
     */
    public Collection<Task> getTasksToBeScheduled() {
        return Task.of(properties.getGranularity(), this);
    }

    /**
     * Moves the time forward (or backward, for a negative duration). On the way forward the time stops at every tick of
     * the scheduled jobs, one per elapsed unit of the configured granularity: {@link #now()} is the time of the tick
     * while its events are published, as if the job had just run, and the time before the call plus the duration once
     * the method returns. Shifting backwards moves the time at once and publishes nothing.
     * <p>
     * Only observers notified synchronously see the time of the tick. A module listener that runs asynchronously sees
     * the time at which it happens to run.
     *
     * @param duration must not be {@literal null}
     * @return this instance
     */
    synchronized Moments shiftBy(Duration duration) {
        Objects.requireNonNull(duration, "Duration must not be null!");
        if (duration.isNegative()) {
            shift = shift.plus(duration);
            return this;
        }
        ZoneId zone = properties.getZoneId();
        ChronoUnit step = publishes(Granularity.HOURS) ? properties.getGranularity().getUnit() : ChronoUnit.HOURS;
        ZonedDateTime current = instant().atZone(zone);
        Instant end = current.toInstant().plus(duration);
        ZonedDateTime tick = first(current, step);
        while (!tick.toInstant().isAfter(end)) {
            // Add instead of set, so that a shift an observer applied meanwhile is kept
            shift = shift.plus(Duration.between(current, tick));
            publishPassed(current.toLocalDate(), tick.toLocalDateTime());
            current = tick;
            tick = next(tick, step);
        }
        shift = shift.plus(Duration.between(current.toInstant(), end));
        return this;
    }

    /**
     * The first tick after the given time, the earlier of two candidates. One step after the start of the current
     * step on the timeline finds the tick of the second pass through an overlap (02:00 CET after 02:30 CEST). The
     * next boundary of the local time finds the tick shortly after a gap that is no multiple of the step (03:00 after
     * 02:40 on Lord Howe Island, where 02:00 becomes 02:30), which the start of the current step falls into. In an
     * overlap that is no multiple of the step (the Chatham Islands repeat 02:45 to 03:45) the start of the current
     * step can belong to the first pass, which puts the timeline candidate in the past: it is dropped then.
     */
    private static ZonedDateTime first(ZonedDateTime current, ChronoUnit step) {
        ZonedDateTime onTimeline = next(current.truncatedTo(step), step);
        LocalDateTime boundary = current.toLocalDateTime().truncatedTo(step).plus(1, step);
        ZonedDateTime local = aligned(ZonedDateTime.ofLocal(boundary, current.getZone(), current.getOffset()), step);
        return local.isBefore(onTimeline) || !onTimeline.isAfter(current) ? local : onTimeline;
    }

    /**
     * The tick after the given one: one unit of elapsed time later, which is the next start of a unit on the wall clock
     * except when the offset of the zone changed by a fraction of the unit in between ({@code Australia/Lord_Howe}
     * moves by 30 minutes). The tick then waits for the next start of a unit.
     */
    private static ZonedDateTime next(ZonedDateTime tick, ChronoUnit step) {
        return aligned(tick.plus(1, step), step);
    }

    /**
     * After a change of the offset that is no multiple of the step, a time may be off the boundaries of the step: the
     * tick is the next boundary then.
     */
    private static ZonedDateTime aligned(ZonedDateTime time, ChronoUnit step) {
        LocalDateTime local = time.toLocalDateTime();
        return isStartOf(local, step) ? time : local.truncatedTo(step).plus(1, step).atZone(time.getZone());
    }

    /**
     * Drops any shift, so that the time is the one of the {@link Clock} again. Publishes nothing.
     *
     * @return this instance
     */
    synchronized Moments reset() {
        shift = Duration.ZERO;
        return this;
    }

    @Override
    public LocalDateTime now() {
        return toLocal(instant());
    }

    @Override
    public LocalDate today() {
        return now().toLocalDate();
    }

    @Override
    public Instant instant() {
        return clock.instant().plus(shift);
    }

    MomentsProperties getProperties() {
        return properties;
    }

    private LocalDateTime toLocal(Instant instant) {
        return LocalDateTime.ofInstant(instant, properties.getZoneId());
    }

    private boolean publishes(Granularity granularity) {
        return properties.getGranularity().includes(granularity);
    }

    private static boolean isStartOf(LocalDateTime boundary, ChronoUnit unit) {
        return boundary.truncatedTo(unit).equals(boundary);
    }

    /**
     * Publishes what the jobs publish at the given tick. The day is over when the date changed since the tick before,
     * which also holds where midnight does not exist because the clocks move forward at that time.
     */
    private void publishPassed(LocalDate previous, LocalDateTime tick) {
        if (publishes(Granularity.SECONDS)) {
            publishSecond(tick.minusSeconds(1));
        }
        if (publishes(Granularity.MINUTES) && isStartOf(tick, ChronoUnit.MINUTES)) {
            publishMinute(tick.minusMinutes(1));
        }
        if (publishes(Granularity.HOURS) && isStartOf(tick, ChronoUnit.HOURS)) {
            publishHour(tick.minusHours(1));
        }
        if (tick.toLocalDate().isAfter(previous)) {
            publishDay(tick.toLocalDate().minusDays(1));
        }
    }

    /**
     * Publishes one event, so that an observer failing on it does not keep the coarser events of the same moment, a
     * {@link YearHasPassed} after a failed {@link DayHasPassed} for example, from being published.
     */
    private void publish(Object event) {
        try {
            events.accept(event);
        } catch (RuntimeException e) {
            LOG.errorf(e, "An observer of %s failed, publishing the next passage of time events", event);
        }
    }

    private void publishSecond(LocalDateTime time) {
        publish(SecondHasPassed.of(time.truncatedTo(ChronoUnit.SECONDS)));
    }

    private void publishMinute(LocalDateTime time) {
        publish(MinuteHasPassed.of(time.truncatedTo(ChronoUnit.MINUTES)));
    }

    private void publishHour(LocalDateTime time) {
        publish(HourHasPassed.of(time.truncatedTo(ChronoUnit.HOURS)));
    }

    private void publishDay(LocalDate date) {
        publish(DayHasPassed.of(date));

        WeekFields weekFields = WeekFields.of(properties.getLocale());
        TemporalField weekOfYear = weekFields.weekOfWeekBasedYear();
        int week = date.get(weekOfYear);
        if (date.plusDays(1).get(weekOfYear) != week) {
            Year weekBasedYear = Year.of(date.get(weekFields.weekBasedYear()));
            publish(WeekHasPassed.of(weekBasedYear, week, properties.getLocale()));
        }

        if (date.getDayOfMonth() == date.lengthOfMonth()) {
            publish(MonthHasPassed.of(YearMonth.from(date)));
        }

        ShiftedQuarter quarter = properties.getShiftedQuarter(date);
        if (quarter.isLastDay(date)) {
            publish(QuarterHasPassed.of(fiscalYear(quarter, date), quarter));
        }

        if (MonthDay.from(date).equals(DEC_31ST)) {
            publish(YearHasPassed.of(Year.from(date)));
        }
    }

    /**
     * The calendar year the fiscal year of the quarter containing the date starts in. A quarter that ends in January
     * 2027 with fiscal years starting in February belongs to the fiscal year 2026.
     */
    private static Year fiscalYear(ShiftedQuarter quarter, LocalDate date) {
        Year year = Year.from(date);
        return quarter.getStartDate(year).isAfter(date) ? year.minusYears(1) : year;
    }

    /**
     * A method of {@link Moments} to be called on a schedule, with the cron expression of that schedule. See
     * {@link Moments#getTasksToBeScheduled()}.
     */
    public static final class Task {

        private final Granularity granularity;
        private final Runnable task;

        private Task(Granularity granularity, Runnable task) {
            this.granularity = granularity;
            this.task = task;
        }

        /**
         * Returns the tasks to be scheduled for the given {@link Granularity} and {@link Moments} instance, the finest
         * first.
         */
        static Collection<Task> of(Granularity granularity, Moments moments) {
            return Stream.of(
                    new Task(Granularity.SECONDS, moments::everySecond),
                    new Task(Granularity.MINUTES, moments::everyMinute),
                    new Task(Granularity.HOURS, moments::everyHour),
                    new Task(Granularity.DAYS, moments::everyMidnight))
                    .filter(it -> granularity.includes(it.granularity))
                    .toList();
        }

        /**
         * Returns the task to run. It publishes the events of the period that has just ended, so it has to run right
         * after the period ends.
         *
         * @return never {@literal null}
         */
        public Runnable getTask() {
            return task;
        }

        /**
         * Returns the cron expression to run the task at, in Quartz syntax with a seconds field, the default
         * {@code quarkus.scheduler.cron-type}: {@code * * * * * ?} (every second), {@code 0 * * * * ?} (every minute),
         * {@code 0 0 * * * ?} (every hour) or {@code 0 0 0 * * ?} (every midnight). Evaluate it in the zone of
         * {@link MomentsProperties#getZoneId()}, so that the daily task runs at midnight of that zone. Spring Modulith
         * returns the same schedules in Spring's syntax.
         *
         * @return never {@literal null}
         */
        public String getExpression() {
            return granularity.getCron();
        }

        /**
         * Returns whether the task publishes the events of the given {@link Granularity}.
         */
        boolean hasGranularity(Granularity granularity) {
            return this.granularity == granularity;
        }

        Granularity getGranularity() {
            return granularity;
        }
    }
}
