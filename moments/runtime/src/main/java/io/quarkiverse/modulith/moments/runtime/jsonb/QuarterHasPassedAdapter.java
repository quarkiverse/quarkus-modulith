package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.time.Year;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.QuarterHasPassed;

/**
 * Writes {@link QuarterHasPassed} as {@code {"year":2026,"quarter":{"quarter":"Q1","startMonth":1}}}, without its
 * derived start and end dates, and creates it through its factory method.
 */
final class QuarterHasPassedAdapter implements JsonbAdapter<QuarterHasPassed, JsonObject> {

    static final String YEAR = "year";
    static final String QUARTER = "quarter";

    private final ShiftedQuarterAdapter quarters = new ShiftedQuarterAdapter();

    @Override
    public JsonObject adaptToJson(QuarterHasPassed moment) {
        return Json.createObjectBuilder()
                .add(YEAR, moment.getYear().getValue())
                .add(QUARTER, quarters.adaptToJson(moment.getQuarter()))
                .build();
    }

    @Override
    public QuarterHasPassed adaptFromJson(JsonObject json) {
        return QuarterHasPassed.of(Year.of(JsonFields.number(json, YEAR)),
                quarters.adaptFromJson(JsonFields.object(json, QUARTER)));
    }
}
