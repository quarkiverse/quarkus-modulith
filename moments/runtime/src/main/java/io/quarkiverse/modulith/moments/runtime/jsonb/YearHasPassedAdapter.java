package io.quarkiverse.modulith.moments.runtime.jsonb;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.YearHasPassed;

/**
 * Writes {@link YearHasPassed} as {@code {"year":2026}} and creates it through its factory method.
 */
final class YearHasPassedAdapter implements JsonbAdapter<YearHasPassed, JsonObject> {

    static final String YEAR = "year";

    @Override
    public JsonObject adaptToJson(YearHasPassed moment) {
        return Json.createObjectBuilder()
                .add(YEAR, moment.getYear().getValue())
                .build();
    }

    @Override
    public YearHasPassed adaptFromJson(JsonObject json) {
        return YearHasPassed.of(JsonFields.number(json, YEAR));
    }
}
