package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.time.Year;
import java.util.Locale;
import java.util.function.Function;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.WeekHasPassed;

/**
 * Writes {@link WeekHasPassed} as
 * {@code {"year":2026,"week":46,"locale":"en-US","startDate":"2026-11-08","endDate":"2026-11-14"}} and creates it
 * through its factory method. The start and end dates are written, as Spring Modulith does, and ignored when reading.
 */
final class WeekHasPassedAdapter implements JsonbAdapter<WeekHasPassed, JsonObject> {

    static final String YEAR = "year";
    static final String WEEK = "week";
    static final String LOCALE = "locale";
    static final String START_DATE = "startDate";
    static final String END_DATE = "endDate";

    private final Function<WeekHasPassed, Locale> locale;

    /**
     * @param locale reads the locale of a week, which the event keeps to itself as in Spring Modulith
     */
    WeekHasPassedAdapter(Function<WeekHasPassed, Locale> locale) {
        this.locale = locale;
    }

    @Override
    public JsonObject adaptToJson(WeekHasPassed moment) {
        return Json.createObjectBuilder()
                .add(YEAR, moment.getYear().getValue())
                .add(WEEK, moment.getWeek())
                .add(LOCALE, locale.apply(moment).toLanguageTag())
                .add(START_DATE, moment.getStartDate().toString())
                .add(END_DATE, moment.getEndDate().toString())
                .build();
    }

    @Override
    public WeekHasPassed adaptFromJson(JsonObject json) {
        return WeekHasPassed.of(Year.of(JsonFields.number(json, YEAR)), JsonFields.number(json, WEEK),
                Locale.forLanguageTag(JsonFields.text(json, LOCALE)));
    }
}
