package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.MinuteHasPassed;

/**
 * Writes {@link MinuteHasPassed} as {@code {"time":"2026-11-16T13:00:05"}} and creates it through its factory method.
 */
final class MinuteHasPassedAdapter implements JsonbAdapter<MinuteHasPassed, JsonObject> {

    static final String TIME = "time";

    @Override
    public JsonObject adaptToJson(MinuteHasPassed moment) {
        return Json.createObjectBuilder()
                .add(TIME, DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(moment.getTime()))
                .build();
    }

    @Override
    public MinuteHasPassed adaptFromJson(JsonObject json) {
        return MinuteHasPassed.of(LocalDateTime.parse(JsonFields.text(json, TIME)));
    }
}
