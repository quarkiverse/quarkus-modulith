package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.time.LocalDate;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.DayHasPassed;

/**
 * Writes {@link DayHasPassed} as {@code {"date":"2026-11-16"}} and creates it through its factory method.
 */
final class DayHasPassedAdapter implements JsonbAdapter<DayHasPassed, JsonObject> {

    static final String DATE = "date";

    @Override
    public JsonObject adaptToJson(DayHasPassed moment) {
        return Json.createObjectBuilder()
                .add(DATE, moment.getDate().toString())
                .build();
    }

    @Override
    public DayHasPassed adaptFromJson(JsonObject json) {
        return DayHasPassed.of(LocalDate.parse(JsonFields.text(json, DATE)));
    }
}
