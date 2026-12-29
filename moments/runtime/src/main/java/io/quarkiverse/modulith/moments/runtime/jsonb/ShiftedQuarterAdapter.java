package io.quarkiverse.modulith.moments.runtime.jsonb;

import java.time.Month;

import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.json.bind.adapter.JsonbAdapter;

import io.quarkiverse.modulith.moments.Quarter;
import io.quarkiverse.modulith.moments.ShiftedQuarter;

/**
 * Writes {@link ShiftedQuarter} as {@code {"quarter":"Q4","startMonth":4}}, without its derived start and end days,
 * and creates it through its factory method.
 */
final class ShiftedQuarterAdapter implements JsonbAdapter<ShiftedQuarter, JsonObject> {

    static final String QUARTER = "quarter";
    static final String START_MONTH = "startMonth";

    @Override
    public JsonObject adaptToJson(ShiftedQuarter quarter) {
        return Json.createObjectBuilder()
                .add(QUARTER, quarter.getQuarter().name())
                .add(START_MONTH, quarter.getStartMonth().getValue())
                .build();
    }

    @Override
    public ShiftedQuarter adaptFromJson(JsonObject json) {
        return ShiftedQuarter.of(Quarter.valueOf(JsonFields.text(json, QUARTER)),
                Month.of(JsonFields.number(json, START_MONTH)));
    }
}
