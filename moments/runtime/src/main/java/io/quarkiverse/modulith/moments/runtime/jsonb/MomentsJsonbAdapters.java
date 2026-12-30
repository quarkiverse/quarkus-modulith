package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.WeekHasPassed;

/**
 * The JSON-B adapters that let a {@code Jsonb} write and read the passage of time events and {@code ShiftedQuarter}.
 * The extension registers them on the application's {@code Jsonb}. The JSON is the one the Jackson 3 module of this
 * extension writes.
 */
public final class MomentsJsonbAdapters {

    /**
     * The adapter classes, which the build registers for reflection: Yasson reads their type arguments.
     */
    public static final List<String> CLASS_NAMES = List.of(SecondHasPassedAdapter.class.getName(),
            MinuteHasPassedAdapter.class.getName(), HourHasPassedAdapter.class.getName(),
            DayHasPassedAdapter.class.getName(), WeekHasPassedAdapter.class.getName(),
            MonthHasPassedAdapter.class.getName(), QuarterHasPassedAdapter.class.getName(),
            YearHasPassedAdapter.class.getName(), ShiftedQuarterAdapter.class.getName());

    private MomentsJsonbAdapters() {
    }

    /**
     * @param weekLocale reads the locale of a week
     * @return one adapter per moment type
     */
    public static JsonbAdapter<?, ?>[] create(Function<WeekHasPassed, Locale> weekLocale) {
        return new JsonbAdapter<?, ?>[] { new SecondHasPassedAdapter(), new MinuteHasPassedAdapter(),
                new HourHasPassedAdapter(), new DayHasPassedAdapter(), new WeekHasPassedAdapter(weekLocale),
                new MonthHasPassedAdapter(), new QuarterHasPassedAdapter(), new YearHasPassedAdapter(),
                new ShiftedQuarterAdapter() };
    }
}
