package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.HourHasPassed;

/**
 * Writes {@link HourHasPassed} as {@code {"time":"2026-11-16T13:00:05"}} and creates it through its factory method.
 */
final class HourHasPassedAdapter implements JsonbAdapter<HourHasPassed, JsonObject> {

    static final String TIME = "time";

    @Override
    public JsonObject adaptToJson(HourHasPassed moment) {
        return Json.createObjectBuilder()
                .add(TIME, DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(moment.getTime()))
                .build();
    }

    @Override
    public HourHasPassed adaptFromJson(JsonObject json) {
        return HourHasPassed.of(LocalDateTime.parse(JsonFields.text(json, TIME)));
    }
}
