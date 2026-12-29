package io.quarkiverse.modulith.moments.support;

import java.time.temporal.ChronoUnit;

/**
 * The finest unit of passage of time events to publish. Each granularity includes the coarser ones: {@link #HOURS}
 * publishes hourly and daily events (and the week, month, quarter and year events derived from the days),
 * {@link #DAYS} only the daily ones.
 */
public enum Granularity {

    /**
     * Publish an event every second, minute, hour and day. As in Spring Modulith 2.2.
     */
    SECONDS(ChronoUnit.SECONDS, "* * * * * ?"),

    /**
     * Publish an event every minute, hour and day. As in Spring Modulith 2.2.
     */
    MINUTES(ChronoUnit.MINUTES, "0 * * * * ?"),

    /**
     * Publish hourly and daily events.
     */
    HOURS(ChronoUnit.HOURS, "0 0 * * * ?"),

    /**
     * Publish daily events only.
     */
    DAYS(ChronoUnit.DAYS, "0 0 0 * * ?");

    private final ChronoUnit unit;
    private final String cron;

    Granularity(ChronoUnit unit, String cron) {
        this.unit = unit;
        this.cron = cron;
    }

    /**
     * The time unit of the finest events.
     *
     * @return never {@literal null}
     */
    public ChronoUnit getUnit() {
        return unit;
    }

    /**
     * The Quartz cron expression of the job that publishes the events of this unit: every second, every minute, every
     * hour or every midnight.
     *
     * @return never {@literal null}
     */
    String getCron() {
        return cron;
    }

    /**
     * Whether events of the given granularity are published when this one is configured.
     *
     * @param other must not be {@literal null}
     * @return {@code true} if {@code other} is this granularity or a coarser one
     */
    public boolean includes(Granularity other) {
        return compareTo(other) <= 0;
    }
}
