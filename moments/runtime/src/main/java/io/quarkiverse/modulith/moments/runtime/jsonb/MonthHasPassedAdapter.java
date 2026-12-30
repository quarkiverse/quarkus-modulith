package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.time.YearMonth;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.MonthHasPassed;

/**
 * Writes {@link MonthHasPassed} as {@code {"month":"2026-02"}} and creates it through its factory method.
 */
final class MonthHasPassedAdapter implements JsonbAdapter<MonthHasPassed, JsonObject> {

    static final String MONTH = "month";

    @Override
    public JsonObject adaptToJson(MonthHasPassed moment) {
        return Json.createObjectBuilder()
                .add(MONTH, moment.getMonth().toString())
                .build();
    }

    @Override
    public MonthHasPassed adaptFromJson(JsonObject json) {
        return MonthHasPassed.of(YearMonth.parse(JsonFields.text(json, MONTH)));
    }
}
